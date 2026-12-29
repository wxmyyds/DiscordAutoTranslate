'use strict';
// Component-boundary fixture, not a Hermes or Android layout test.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');
const script = fs.readFileSync('app/src/main/assets/forum.js', 'utf8');

function bundlesFromVersionJava(version) {
    const src = fs.readFileSync(
        'app/src/main/java/io/github/wxmyyds/discordautotranslate/versions/Discord' + version + '.java',
        'utf8');
    const nativeMatch = src.match(/\.put\("nativeModule",\s*"([^"]+)"\)/);
    assert.ok(nativeMatch, 'nativeModule missing in Discord' + version + '.java');
    const entries = [];
    const bundleRe = /\.put\("([0-9a-f]{40})",\s*new JSONObject\(\)((?:\s*\.put\("[a-zA-Z]+",\s*\d+\))+)\)/g;
    let match;
    while ((match = bundleRe.exec(src)) !== null) {
        const modules = {};
        const modRe = /\.put\("([a-zA-Z]+)",\s*(\d+)\)/g;
        let mod;
        while ((mod = modRe.exec(match[2])) !== null) modules[mod[1]] = Number(mod[2]);
        assert.equal(Object.keys(modules).length, 12, 'Expected 12 module IDs for ' + match[1]);
        entries.push({hash: match[1], modules, nativeModule: nativeMatch[1]});
    }
    assert.ok(entries.length > 0, 'No forum bundles in Discord' + version + '.java');
    return entries;
}

for (const version of [340013, 352017, 359024]) {
    for (const bundle of bundlesFromVersionJava(version)) {
        test('forum JSX bindings ' + version + ' ' + bundle.hash.slice(0, 8), async () => {
            const config = {modules: bundle.modules, prefix: 'test:', nativeModule: bundle.nativeModule};
            const m = config.modules;
            const env = {};
            vm.runInNewContext(script + '(globalThis,' + JSON.stringify(config) + ');', env);
            const factories = new Map();
            const define = (factory, id) => factories.set(id, factory);
            env.__d = define;
            const element = (type, props, key) => ({type, props, key});
            const requests = [];
            let iconRequests = 0;
            const translateUri = 'data:image/png;base64,AA==';
            const errorUri = 'data:image/png;base64,BB==';
            const thread = {id: '123456789012345678', name: 'Title', guild_id: '234567890123456789',
                parent_id: '345678901234567890', isForumPost: () => true};
            const responses = [];
            let scope, data, cleanup;
            const react = {
                Fragment: 'fragment',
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
            const native = {View: 'view', Pressable: 'button', Text: 'text', Image: 'image',
                DeviceEventEmitter: {addListener: () => ({remove() { removed = true; }})},
                TurboModuleRegistry: {getEnforcing(name) {
                    assert.equal(name, 'NativeCacheModule');
                    return {getItem: async str => {
                        assert.ok(str.startsWith(config.prefix));
                        const payload = str.slice(config.prefix.length);
                        if (payload === 'icons') {
                            iconRequests++;
                            return JSON.stringify({translate: translateUri, error: errorUri});
                        }
                        requests.push(JSON.parse(payload));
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
            const [provider, buttonWrapper] = view.props.children;
            const button = buttonWrapper.type(buttonWrapper.props);
            assert.equal(button.type, 'button');
            assert.equal(button.props.style.top, 0);
            assert.equal(button.props.style.right, 0);
            const iconEl = button.props.children;
            assert.equal(iconEl.type, 'image');
            assert.equal(iconEl.props.source.uri, translateUri);
            assert.equal(iconEl.props.style.tintColor, '#5865f2');
            assert.equal(iconRequests, 1);
            let stopped = false;
            button.props.onPress({stopPropagation() { stopped = true; }});
            assert.ok(stopped);
            assert.equal(requests.at(-1).action, 'click');
            assert.equal(iconRequests, 1);
            scope = provider.props.value;
            for (const id of [m.listBody, m.gridHeader, m.shared]) {
                const title = jsx[id]('title', {title: 'Title', hasUnreads: true, isForumPost: true, accessibleTitle: 'Title'});
                assert.equal(title.type(title.props).props.title, '标题');
            }
            const detailTitle = jsx[m.beginning]('title', {title: 'Title', isForumPost: true, accessibleTitle: 'Title'});
            assert.equal(detailTitle.props.inlineToggle, true);
            const detailTitleEl = detailTitle.type(detailTitle.props).props.title;
            assert.equal(detailTitleEl.type, 'fragment');
            assert.equal(detailTitleEl.props.children[0], '标题');
            const inlineBtn = detailTitleEl.props.children[1].type(detailTitleEl.props.children[1].props);
            assert.equal(inlineBtn.type, 'text');
            assert.equal(inlineBtn.props.accessibilityRole, 'button');
            assert.equal(inlineBtn.props.children[0], ' ');
            assert.equal(inlineBtn.props.children[1].type, 'image');
            assert.equal(inlineBtn.props.children[1].props.source.uri, translateUri);
            let detailStopped = false;
            inlineBtn.props.onPress({stopPropagation() { detailStopped = true; }});
            assert.ok(detailStopped);
            assert.equal(requests.at(-1).action, 'click');

            const opaque = element('mention', {children: 'Do not send'});
            function SpoilerRevealProvider({children}) { return children; }
            scope = {...scope, preview: '["Body"]', state: {texts: ['标题', '正文']}};
            const body = jsx[m.preview]('text', {lineClamp: 2, children: element(SpoilerRevealProvider, {
                children: [element('markup', {children: 'Body'}), opaque]
            })});
            const projected = body.type(body.props);
            assert.equal(projected.props.children.type, SpoilerRevealProvider);
            assert.equal(projected.props.children.props.children[0].props.children, '正文');
            assert.equal(projected.props.children.props.children[1], opaque);
            assert.equal(projected.props.lineClamp, 2);
            const detailScope = jsx[m.beginning]('detail', {channel: thread});
            assert.equal(detailScope.props.card, undefined);
            assert.equal(detailScope.props.showButton, true);
            assert.equal(jsx[m.header]('header', {channelId: thread.id, guildId: thread.guild_id}).props.thread, thread);
            const ordinary = {...thread, isForumPost: () => false};
            assert.equal(jsx[m.beginning]('detail', {channel: ordinary}).type, 'detail');
        });
    }
}
