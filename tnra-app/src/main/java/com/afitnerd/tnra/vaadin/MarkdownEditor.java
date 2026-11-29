package com.afitnerd.tnra.vaadin;

import com.vaadin.flow.component.AbstractSinglePropertyField;
import com.vaadin.flow.component.Focusable;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;

/**
 * Rich text field whose value is markdown.
 *
 * <p>Members see and edit formatted text; the value that reaches the server (and the
 * database) is the markdown source. Read-only mode drops the toolbar and renders the
 * formatted content. The value syncs when the editor loses focus, like the
 * {@code TextArea} it replaces.
 */
@Tag("tnra-markdown-editor")
@NpmPackage(value = "@tiptap/core", version = MarkdownEditor.TIPTAP_VERSION)
@NpmPackage(value = "@tiptap/pm", version = MarkdownEditor.TIPTAP_VERSION)
@NpmPackage(value = "@tiptap/starter-kit", version = MarkdownEditor.TIPTAP_VERSION)
@NpmPackage(value = "@tiptap/markdown", version = MarkdownEditor.TIPTAP_VERSION)
@JsModule("./components/markdown-editor.ts")
public class MarkdownEditor extends AbstractSinglePropertyField<MarkdownEditor, String>
    implements HasSize, HasStyle, Focusable<MarkdownEditor> {

    static final String TIPTAP_VERSION = "3.34.0";

    public MarkdownEditor() {
        super("value", "", false);
    }

    public MarkdownEditor(String label) {
        this();
        setLabel(label);
    }

    public void setLabel(String label) {
        getElement().setProperty("label", label == null ? "" : label);
    }

    public String getLabel() {
        return getElement().getProperty("label", "");
    }
}
