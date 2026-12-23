'use strict';
// Component-boundary fixture, not a Hermes or Android layout test.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');
const script = fs.readFileSync('app/src/main/assets/forum.js', 'utf8');

for (const version of [340013, 352017]) test('forum JSX bindings ' + version, async () => {
    const {hooks} = require('../../main/assets/hook-config/' + version + '.json');
    const config = {modules: hooks['forum.assets'].modules, prefix: 'test:',
        nativeModule: hooks['forum.request'].nativeModule};
    const m = config.modules;
    const env = {};
    vm.runInNewContext(script + '(globalThis,' + JSON.stringify(config) + ');', env);
    const factories = new Map();
    const define = (factory, id) => factories.set(id, factory);
    env.__d = define;
    const element = (type, props, key) => ({type, props, key});
    const requests = [];
    const thread = {id: '123456789012345678', name: 'Title', guild_id: '234567890123456789',
        parent_id: '345678901234567890', isForumPost: () => true};
    const responses = [];
    let scope, data, cleanup;
    const react = {
        createElement(type, props, ...children) {
            return element(type, {...props, children: children.length === 1 ? children[0] : children});
        },
        cloneElement: (node, props) => element(node.type, {...node.props, ...props}),
        isValidElement: node => !!node && !!node.type,
        createContext: () => ({Provider: 'provider'}), useContext: () => scope,
        useMemo: fn => data || (data = fn()), useRef: current => ({current}), useCallback: fn => fn,
        useState: initial => [initial === null ? responses.at(-1) : initial, v => responses.push(v)],
        useEffect: fn => { cleanup = fn(); }
    };
    let removed = false;
    const native = {View: 'view', Pressable: 'button', Text: 'text',
        DeviceEventEmitter: {addListener: () => ({remove() { removed = true; }})},
        TurboModuleRegistry: {getEnforcing(name) {
            assert.equal(name, 'NativeCacheModule');
            return {getItem: async str => {
                assert.ok(str.startsWith(config.prefix));
                requests.push(JSON.parse(str.slice(config.prefix.length)));
                return JSON.stringify({texts: ['标题'], status: 'TRANSLATED'});
            }};
        }}};
    const modules = new Map([[m.jsx, {jsx: element, jsxs: element}], [m.native, native],
        [m.react, react], [m.channels, {default: {getChannel: () => thread}}],
        [m.markup, {MarkupText: 'markup'}]]);
    const jsx = {};
    for (const id of [0, m.post, m.gridHeader, m.listBody, m.preview, m.beginning, m.header, m.shared]) {
        env.__d((global, load) => { jsx[id] = load(m.jsx).jsx; }, id, [m.jsx]);
        factories.get(id)(env, key => modules.get(key));
    }
    assert.equal(env.__d, define);
    assert.equal(jsx[0], element);
    const props = {thread, parentChannel: {id: thread.parent_id}, firstMessage: {}, hasUnreads: true};
    assert.equal(jsx[m.post]('footer', props).type, 'footer');
    const card = jsx[m.post]('list', {...props, firstMessageLoaded: true, media: [], messageContent: ['Body']});
    assert.equal(card.props.showPreview, true);
    assert.equal(jsx[m.post]('list', {...props, media: [], firstMessageLoaded: true,
        messageContent: ['Hidden'], senderModifier: 'blocked'}).props.showPreview, false);
    card.type(card.props);
    await new Promise(resolve => setImmediate(resolve));
    cleanup();
    assert.ok(removed);
    const view = card.type(card.props);
    assert.equal(view.props.children.length, 2);
    const [provider, button] = view.props.children;
    assert.equal(button.type, 'button');
    assert.equal(button.props.style.top, 0);
    assert.equal(button.props.style.right, 0);
    let stopped = false;
    button.props.onPress({stopPropagation() { stopped = true; }});
    assert.ok(stopped);
    assert.equal(requests.at(-1).action, 'click');
    scope = provider.props.value;
    for (const id of [m.listBody, m.gridHeader, m.beginning, m.shared]) {
        const title = jsx[id]('title', {title: 'Title', hasUnreads: true, isForumPost: true, accessibleTitle: 'Title'});
        assert.equal(title.type(title.props).props.title, '标题');
    }
    const opaque = element('mention', {children: 'Do not send'});
    scope = {...scope, preview: '["Body"]', state: {texts: ['标题', '正文']}};
    const body = jsx[m.preview]('text', {lineClamp: 2, children: [element('markup', {children: 'Body'}), opaque]});
    const projected = body.type(body.props);
    assert.equal(projected.props.children[0].props.children, '正文');
    assert.equal(projected.props.children[1], opaque);
    assert.equal(projected.props.lineClamp, 2);
    assert.equal(jsx[m.beginning]('detail', {channel: thread}).props.card, undefined);
    assert.equal(jsx[m.header]('header', {channelId: thread.id, guildId: thread.guild_id}).props.thread, thread);
    const ordinary = {...thread, isForumPost: () => false};
    assert.equal(jsx[m.beginning]('detail', {channel: ordinary}).type, 'detail');
});
