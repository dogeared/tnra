package com.afitnerd.tnra.vaadin;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownEditorTest {

    @Test
    void startsEmptyWithNoLabel() {
        MarkdownEditor editor = new MarkdownEditor();

        assertEquals("", editor.getValue());
        assertEquals("", editor.getLabel());
        assertEquals("tnra-markdown-editor", editor.getElement().getTag());
    }

    @Test
    void labelConstructorSetsLabelProperty() {
        MarkdownEditor editor = new MarkdownEditor("Best");

        assertEquals("Best", editor.getLabel());
        assertEquals("Best", editor.getElement().getProperty("label"));
    }

    @Test
    void nullLabelClearsLabel() {
        MarkdownEditor editor = new MarkdownEditor("Best");

        editor.setLabel(null);

        assertEquals("", editor.getLabel());
    }

    @Test
    void valueIsTheMarkdownSourceOnTheElement() {
        MarkdownEditor editor = new MarkdownEditor();

        editor.setValue("some **bold** text");

        assertEquals("some **bold** text", editor.getValue());
        assertEquals("some **bold** text", editor.getElement().getProperty("value"));
    }

    @Test
    void valueChangeNotifiesListeners() {
        MarkdownEditor editor = new MarkdownEditor();
        AtomicReference<String> seen = new AtomicReference<>();
        editor.addValueChangeListener(event -> seen.set(event.getValue()));

        editor.setValue("- item");

        assertEquals("- item", seen.get());
    }

    @Test
    void readOnlyIsMirroredToTheElement() {
        MarkdownEditor editor = new MarkdownEditor();

        editor.setReadOnly(true);
        assertTrue(editor.isReadOnly());
        assertTrue(editor.getElement().getProperty("readonly", false));

        editor.setReadOnly(false);
        assertFalse(editor.getElement().getProperty("readonly", false));
    }
}
