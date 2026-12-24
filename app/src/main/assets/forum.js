// Loaded immediately before the verified Hermes bundle. The invocation and profile are
// appended by ForumHooks. Never patch React, a global Text component or a channel record.
(function installForum(global, config) {
    'use strict';
    const m = config.modules;
    const targets = new Set([m.post, m.gridHeader, m.listBody, m.preview, m.beginning, m.header, m.shared]);
    let components;

    function createComponents(require) {
        const React = require(m.react);
        const RN = require(m.native);
        const h = React.createElement;
        const Forum = React.createContext(null);
        const transport = RN.TurboModuleRegistry.getEnforcing(config.nativeModule);
        let icons;
        const send = (data, action) => transport.getItem(config.prefix + JSON.stringify({...data, action}));

        function isTransparentTextContainer(type) {
            if (type === React.Fragment || type === RN.Text
                    || type === require(m.markup).MarkupText) return true;
            return typeof type === 'function'
                && (type.displayName === 'SpoilerRevealProvider' || type.name === 'SpoilerRevealProvider');
        }

        // Project only visible text slots. Never inspect arbitrary props, message.content,
        // attachment descriptions, entity payloads, or the contents of hidden components.
        function project(node, visit) {
            if (typeof node === 'string') return node.trim() ? visit(node) : node;
            if (Array.isArray(node)) return node.map(child => project(child, visit));
            if (!React.isValidElement(node)) return node;
            const props = node.props;
            if (!isTransparentTextContainer(node.type)) return node;
            if (props.onPress || props.onLongPress || props.accessibilityElementsHidden) return node;
            return React.cloneElement(node, {children: project(props.children, visit)});
        }

        function ToggleButton({state, images, onPress, inline}) {
            if (!state) return null;
            const failed = state.status === 'FAILED';
            const busy = state.status === 'TRANSLATING';
            const color = failed ? '#ed4245' : !state.original && state.status === 'TRANSLATED'
                ? '#5865f2' : '#9298a4';
            const icon = busy ? h(RN.ActivityIndicator, {size: 'small', color}) :
                h(RN.Image, {source: {uri: failed ? images.error : images.translate},
                    accessible: false, style: {width: 21, height: 21, tintColor: color}});
            if (inline) {
                return h(RN.Text, {
                    accessibilityRole: 'button',
                    accessibilityLabel: failed ? '切换原文或重试翻译' : '切换原文和译文',
                    onPress: event => { if (event && event.stopPropagation) event.stopPropagation(); onPress(); }
                }, ' ', icon);
            }
            return h(RN.Pressable, {
                accessibilityRole: 'button', accessibilityLabel: failed ? '切换原文或重试翻译' : '切换原文和译文',
                style: {position: 'absolute', right: 0, top: 0, width: 34, height: 34,
                    alignItems: 'center', justifyContent: 'center', zIndex: 1},
                onPress: event => { event.stopPropagation(); onPress(); }
            }, icon);
        }

        function Scope({thread, list, card, showButton, showPreview, children}) {
            const needIcons = !!(card || showButton);
            const [preview, setPreview] = React.useState('[]');
            const [result, setResult] = React.useState(null);
            const data = React.useMemo(() => ({thread: thread.id, guild: thread.guild_id, list,
                texts: [thread.name, ...JSON.parse(preview)]}), [thread.id, thread.guild_id, thread.name, list, preview]);
            const serial = React.useRef(0);
            const update = React.useCallback(action => {
                const token = ++serial.current;
                if (needIcons && !icons) {
                    const loading = transport.getItem(config.prefix + 'icons').then(raw => {
                        if (!raw) throw new Error('Missing forum icons');
                        return JSON.parse(raw);
                    });
                    icons = loading.catch(error => { if (icons === loading) icons = null; throw error; });
                }
                Promise.all([send(data, action), needIcons ? icons : null]).then(([raw, images]) => {
                    if (serial.current === token) setResult(raw ? {data, images, value: JSON.parse(raw)} : null);
                }, () => { if (serial.current === token) setResult(null); });
            }, [data, needIcons]);
            React.useEffect(() => {
                const subscription = RN.DeviceEventEmitter.addListener(config.prefix, row => {
                    if (row === 'forum:' + data.thread) update('read');
                });
                update('bind');
                return () => { ++serial.current; subscription.remove(); };
            }, [data, update]);
            const state = result && result.data === data ? result.value : null;
            const images = result && result.data === data ? result.images : null;
            const onToggle = React.useCallback(() => update('click'), [update]);
            const value = {name: thread.name, state, images, onToggle, preview, setPreview, showPreview};
            const content = h(Forum.Provider, {value}, children);
            if (!card) return content;
            return h(RN.View, {style: {position: 'relative', paddingRight: state ? 34 : 0}}, content,
                h(ToggleButton, {state, images, onPress: onToggle, inline: false}));
        }

        function Title({element, inlineToggle}) {
            const scope = React.useContext(Forum);
            if (!scope || !scope.state) return element;
            const props = element.props;
            const replace = text => text === scope.name ? scope.state.texts[0] : text;
            let title = project(props.title, replace);
            if (inlineToggle && scope.images) {
                title = h(React.Fragment, null, title,
                    h(ToggleButton, {state: scope.state, images: scope.images, onPress: scope.onToggle, inline: true}));
            }
            const patch = {title};
            if (props.accessibleTitle === scope.name) patch.accessibleTitle = replace(scope.name);
            return React.cloneElement(element, patch);
        }

        function Preview({element}) {
            const scope = React.useContext(Forum);
            const slots = [];
            if (scope && scope.showPreview)
                project(element.props.children, text => { slots.push(text); return text; });
            const signature = JSON.stringify(slots);
            const register = scope && scope.setPreview;
            React.useEffect(() => {
                if (!register) return;
                register(signature);
                return () => register('[]');
            }, [register, signature]);
            if (!slots.length || !scope.state || scope.preview !== signature) return element;
            let slot = 1;
            const children = project(element.props.children, () => scope.state.texts[slot++]);
            return React.cloneElement(element, {children});
        }

        return function decorate(id, element) {
            const p = element.props;
            if (id === m.post && p.thread && p.parentChannel && 'firstMessage' in p && 'media' in p) {
                const thread = p.thread;
                if (thread.isForumPost() && thread.parent_id === p.parentChannel.id && thread.name)
                    return h(Scope, {key: thread.id, thread, list: 'messageContent' in p, card: true,
                        showPreview: !!(p.firstMessageLoaded && p.firstMessage && p.messageContent
                            && !p.firstMessage.blocked && !p.firstMessage.ignored && !p.senderModifier)}, element);
            }
            if (id === m.beginning && p.channel && typeof p.channel.isForumPost === 'function'
                    && p.channel.isForumPost() && p.channel.name)
                return h(Scope, {key: p.channel.id, thread: p.channel, list: false, showButton: true}, element);
            if (id === m.header && p.channelId && p.guildId) {
                const channel = require(m.channels).default.getChannel(p.channelId);
                if (channel && channel.isForumPost() && channel.name)
                    return h(Scope, {key: channel.id, thread: channel, list: false}, element);
            }
            if ((id === m.beginning && p.isForumPost === true && 'title' in p)
                    || (id === m.shared && 'accessibleTitle' in p && 'title' in p)
                    || ((id === m.gridHeader || id === m.listBody) && 'title' in p && 'hasUnreads' in p))
                return h(Title, {key: element.key, element, inlineToggle: id === m.beginning});
            if (id === m.preview && 'lineClamp' in p && 'children' in p)
                return h(Preview, {key: element.key, element});
            return element;
        };
    }

    // Metro factories cache the JSX functions during import. Substitute the dependency
    // only for these factories, before their first evaluation, then restore __d.
    Object.defineProperty(global, '__d', {configurable: true, set(define) {
        function register(factory, id, deps, ...extra) {
            if (targets.delete(id)) {
                const original = factory;
                factory = function (g, require, ...rest) {
                    function scoped(moduleId) {
                        const exports = require(moduleId);
                        if (moduleId !== m.jsx) return exports;
                        const decorate = jsx => function (...args) {
                            const element = jsx(...args);
                            if (!components) components = createComponents(require);
                            return components(id, element);
                        };
                        return {...exports, jsx: decorate(exports.jsx), jsxs: decorate(exports.jsxs)};
                    }
                    return original.call(this, g, scoped, ...rest);
                };
                if (!targets.size) global.__d = define;
            }
            return define.call(this, factory, id, deps, ...extra);
        }
        Object.defineProperty(global, '__d', {configurable: true, writable: true, value: register});
    }});
})
