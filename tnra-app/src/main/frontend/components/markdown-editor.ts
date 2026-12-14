import { Editor } from '@tiptap/core';
import StarterKit from '@tiptap/starter-kit';
import { Markdown } from '@tiptap/markdown';

/**
 * <tnra-markdown-editor> — a WYSIWYG editor whose value is a markdown string.
 *
 * The server only ever sees markdown: `value` is parsed into the editor on the way in and
 * serialized back on the way out. `value-changed` fires when the editor loses focus with
 * edits in it, matching the change-on-blur behaviour of the text areas this replaces.
 * With `readonly` set the toolbar is hidden and the content renders as formatted text.
 *
 * Renders into the light DOM so the app's stylesheets (post-view.css) can theme it.
 */

type Command = {
    name: string;
    label: string;
    icon: string;
    run: (editor: Editor) => void;
    isActive: (editor: Editor) => boolean;
};

const svg = (body: string) =>
    `<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" ` +
    `stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${body}</svg>`;

const COMMANDS: Command[] = [
    {
        name: 'bold',
        label: 'Bold',
        icon: svg('<path d="M7 5h6a3.5 3.5 0 0 1 0 7H7z"/><path d="M7 12h7a3.5 3.5 0 0 1 0 7H7z"/>'),
        run: (e) => e.chain().focus().toggleBold().run(),
        isActive: (e) => e.isActive('bold'),
    },
    {
        name: 'italic',
        label: 'Italic',
        icon: svg('<path d="M10 5h7M7 19h7M14 5l-4 14"/>'),
        run: (e) => e.chain().focus().toggleItalic().run(),
        isActive: (e) => e.isActive('italic'),
    },
    {
        name: 'strike',
        label: 'Strikethrough',
        icon: svg('<path d="M4 12h16"/><path d="M16 7.5C16 6 14.5 5 12 5S8 6 8 8c0 1 .5 1.8 1.5 2.5"/>' +
            '<path d="M8 16.5c0 1.5 1.5 2.5 4 2.5s4-1 4-3c0-.7-.2-1.3-.6-1.8"/>'),
        run: (e) => e.chain().focus().toggleStrike().run(),
        isActive: (e) => e.isActive('strike'),
    },
    {
        name: 'heading',
        label: 'Heading',
        icon: svg('<path d="M6 5v14M18 5v14M6 12h12"/>'),
        run: (e) => e.chain().focus().toggleHeading({ level: 2 }).run(),
        isActive: (e) => e.isActive('heading'),
    },
    {
        name: 'bulletList',
        label: 'Bulleted list',
        icon: svg('<path d="M9 6h11M9 12h11M9 18h11"/><circle cx="4.5" cy="6" r="1"/>' +
            '<circle cx="4.5" cy="12" r="1"/><circle cx="4.5" cy="18" r="1"/>'),
        run: (e) => e.chain().focus().toggleBulletList().run(),
        isActive: (e) => e.isActive('bulletList'),
    },
    {
        name: 'orderedList',
        label: 'Numbered list',
        icon: svg('<path d="M10 6h10M10 12h10M10 18h10"/><path d="M4 4.5l1.5-.5v4M4 8h3"/>' +
            '<path d="M4 14.5c0-1 3-1 3 .3 0 1-3 1.7-3 3.2h3"/>'),
        run: (e) => e.chain().focus().toggleOrderedList().run(),
        isActive: (e) => e.isActive('orderedList'),
    },
    {
        name: 'blockquote',
        label: 'Quote',
        icon: svg('<path d="M5 5v14"/><path d="M10 8h9M10 12h9M10 16h6"/>'),
        run: (e) => e.chain().focus().toggleBlockquote().run(),
        isActive: (e) => e.isActive('blockquote'),
    },
];

let nextId = 0;

/**
 * Fields Tab can move between. The editor itself is included as one stop; its internal
 * content and toolbar are not, so Tab does not walk through the formatting controls.
 */
const EDITABLE_FIELD_SELECTOR = [
    'tnra-markdown-editor',
    'input:not([type="hidden"])',
    'textarea',
    'vaadin-text-field',
    'vaadin-text-area',
    'vaadin-integer-field',
    'vaadin-number-field',
    'vaadin-email-field',
    'vaadin-password-field',
].join(',');

export class TnraMarkdownEditor extends HTMLElement {
    private editor?: Editor;
    private labelEl?: HTMLLabelElement;
    private toolbarEl?: HTMLDivElement;
    private buttons = new Map<string, HTMLButtonElement>();

    private currentValue = '';
    private currentLabel = '';
    private isReadonly = false;
    /** True once the user has changed the document since the last value sync. */
    private dirty = false;

    connectedCallback() {
        // Properties assigned before the element was upgraded live as own properties and
        // would shadow the accessors below; re-apply them through the setters.
        this.upgradeProperty('value');
        this.upgradeProperty('label');
        this.upgradeProperty('readonly');

        if (!this.editor) {
            this.render();
        }
    }

    disconnectedCallback() {
        this.flush();
        this.editor?.destroy();
        this.editor = undefined;
        this.buttons.clear();
        this.replaceChildren();
    }

    get value(): string {
        return this.currentValue;
    }

    set value(value: string | null | undefined) {
        const next = value ?? '';
        if (next === this.currentValue) {
            return;
        }
        this.currentValue = next;
        this.dirty = false;
        this.editor?.commands.setContent(next, { contentType: 'markdown', emitUpdate: false });
    }

    get label(): string {
        return this.currentLabel;
    }

    set label(label: string | null | undefined) {
        this.currentLabel = label ?? '';
        this.applyLabel();
    }

    get readonly(): boolean {
        return this.isReadonly;
    }

    set readonly(readonly: boolean) {
        this.isReadonly = !!readonly;
        this.applyReadonly();
    }

    focus() {
        this.editor?.commands.focus();
    }

    private upgradeProperty(name: 'value' | 'label' | 'readonly') {
        if (Object.prototype.hasOwnProperty.call(this, name)) {
            const pending = (this as any)[name];
            delete (this as any)[name];
            (this as any)[name] = pending;
        }
    }

    private render() {
        const id = `tnra-md-${nextId++}`;

        this.labelEl = document.createElement('label');
        this.labelEl.className = 'md-label';
        this.labelEl.id = `${id}-label`;
        // A <label> can't target a contenteditable, so route clicks to the editor by hand.
        this.labelEl.addEventListener('click', () => this.focus());

        const box = document.createElement('div');
        box.className = 'md-box';

        this.toolbarEl = document.createElement('div');
        this.toolbarEl.className = 'md-toolbar';
        this.toolbarEl.setAttribute('role', 'toolbar');
        this.toolbarEl.setAttribute('aria-label', 'Formatting');
        for (const command of COMMANDS) {
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'md-button';
            // Formatting is applied from the editor, so keep the toolbar out of the
            // Tab order; Tab should move straight between the post's fields.
            button.tabIndex = -1;
            button.title = command.label;
            button.setAttribute('aria-label', command.label);
            button.setAttribute('aria-pressed', 'false');
            button.innerHTML = command.icon;
            // Keep focus (and the mobile keyboard) in the editor while tapping the toolbar.
            button.addEventListener('mousedown', (event) => event.preventDefault());
            button.addEventListener('click', () => {
                if (this.editor && !this.isReadonly) {
                    command.run(this.editor);
                }
            });
            this.buttons.set(command.name, button);
            this.toolbarEl.appendChild(button);
        }

        const content = document.createElement('div');
        content.className = 'md-content';

        box.append(this.toolbarEl, content);
        this.replaceChildren(this.labelEl, box);

        this.editor = new Editor({
            element: content,
            extensions: [
                // Underline has no markdown form, so it could not survive a save.
                StarterKit.configure({
                    underline: false,
                    heading: { levels: [1, 2, 3] },
                    link: { openOnClick: false, autolink: true },
                }),
                // breaks: a single newline is a line break, so plain-text posts written
                // before this editor existed keep their line structure.
                Markdown.configure({ markedOptions: { gfm: true, breaks: true } }),
            ],
            content: this.currentValue,
            contentType: 'markdown',
            editable: !this.isReadonly,
            editorProps: {
                attributes: {
                    class: 'md-prose',
                    role: 'textbox',
                    'aria-multiline': 'true',
                    'aria-labelledby': this.labelEl.id,
                },
                // Tab moves between post fields rather than into the formatting toolbar
                // or indenting a list item.
                handleKeyDown: (_view, event) => {
                    if (event.key !== 'Tab' || event.altKey || event.ctrlKey || event.metaKey) {
                        return false;
                    }
                    return this.focusAdjacentField(event.shiftKey ? -1 : 1);
                },
            },
            onUpdate: () => {
                this.dirty = true;
            },
            onTransaction: () => this.updateToolbar(),
            onBlur: ({ event }) => {
                const next = (event as FocusEvent).relatedTarget;
                if (next instanceof Node && this.contains(next)) {
                    return; // focus moved to our own toolbar
                }
                this.flush();
            },
        });

        // Read-only content is not editable, so let its links behave like links.
        content.addEventListener('click', (event) => {
            const link = (event.target as HTMLElement).closest?.('a');
            if (!link) {
                return;
            }
            event.preventDefault();
            if (this.isReadonly && link.href) {
                window.open(link.href, '_blank', 'noopener,noreferrer');
            }
        });

        this.applyLabel();
        this.applyReadonly();
        this.updateToolbar();
    }

    /**
     * Moves focus to the previous or next editable field in the page, skipping read-only
     * and hidden ones. Returns false when there is nowhere to go, so the browser can keep
     * its default Tab behaviour.
     */
    private focusAdjacentField(direction: 1 | -1): boolean {
        const fields = Array.from(document.querySelectorAll<HTMLElement>(EDITABLE_FIELD_SELECTOR))
            .filter((field) => this.isEditableField(field));
        const index = fields.indexOf(this);
        if (index === -1) {
            return false;
        }
        const target = fields[index + direction];
        if (!target) {
            return false;
        }
        // Commit our pending edits before leaving, as a blur would.
        this.flush();
        target.focus();
        return true;
    }

    private isEditableField(field: HTMLElement): boolean {
        if (field.hasAttribute('readonly') || field.hasAttribute('disabled')) {
            return false;
        }
        const control = field as HTMLInputElement & { readOnly?: boolean; disabled?: boolean };
        if (control.readOnly || control.disabled) {
            return false;
        }
        return field.getClientRects().length > 0;
    }

    /** Publishes pending edits to the server as markdown. */
    private flush() {
        if (!this.editor || !this.dirty) {
            return;
        }
        this.dirty = false;
        // The serializer pads the end of the document with blank lines; they carry no content.
        const markdown = this.editor.getMarkdown().trimEnd();
        if (markdown === this.currentValue) {
            return;
        }
        this.currentValue = markdown;
        this.dispatchEvent(new CustomEvent('value-changed', { detail: { value: markdown } }));
    }

    private applyLabel() {
        if (this.labelEl) {
            this.labelEl.textContent = this.currentLabel;
            this.labelEl.hidden = !this.currentLabel;
        }
    }

    private applyReadonly() {
        this.toggleAttribute('readonly', this.isReadonly);
        if (this.toolbarEl) {
            this.toolbarEl.hidden = this.isReadonly;
        }
        if (this.editor && this.editor.isEditable === this.isReadonly) {
            this.editor.setEditable(!this.isReadonly, false);
            this.editor.view.dom.setAttribute('aria-readonly', String(this.isReadonly));
        }
    }

    private updateToolbar() {
        if (!this.editor) {
            return;
        }
        for (const command of COMMANDS) {
            const active = command.isActive(this.editor);
            const button = this.buttons.get(command.name);
            button?.classList.toggle('is-active', active);
            button?.setAttribute('aria-pressed', String(active));
        }
    }
}

if (!customElements.get('tnra-markdown-editor')) {
    customElements.define('tnra-markdown-editor', TnraMarkdownEditor);
}
