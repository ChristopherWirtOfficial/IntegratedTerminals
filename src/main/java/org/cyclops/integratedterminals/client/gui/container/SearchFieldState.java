package org.cyclops.integratedterminals.client.gui.container;

import net.minecraft.client.gui.components.EditBox;

/**
 * What a text field holds besides its looks: the text, where the cursor is, what is selected, and if it has focus.
 * Used to carry a search field over when its screen is rebuilt.
 *
 * @param value          The text.
 * @param cursor         The cursor position.
 * @param selectionOther The other end of the selection, equal to the cursor position if nothing is selected.
 * @param focused        If the field has focus.
 */
public record SearchFieldState(String value, int cursor, int selectionOther, boolean focused) {

    public static SearchFieldState of(EditBox field) {
        return of(field.getValue(), field.getCursorPosition(), field.getHighlighted(), field.isFocused());
    }

    /**
     * @param value       The text.
     * @param cursor      The cursor position.
     * @param highlighted The selected part of the text, which starts or ends at the cursor.
     * @param focused     If the field has focus.
     * @return The state, with the other end of the selection derived from the selected text.
     */
    public static SearchFieldState of(String value, int cursor, String highlighted, boolean focused) {
        cursor = Math.max(0, Math.min(cursor, value.length()));
        int length = highlighted == null ? 0 : highlighted.length();
        int other = cursor;
        if (length > 0) {
            if (cursor >= length && value.startsWith(highlighted, cursor - length)) {
                // The selection ends at the cursor
                other = cursor - length;
            } else if (cursor + length <= value.length() && value.startsWith(highlighted, cursor)) {
                // The selection starts at the cursor
                other = cursor + length;
            }
        }
        return new SearchFieldState(value, cursor, other, focused);
    }

    public void applyTo(EditBox field) {
        field.setValue(value);
        field.setCursorPosition(Math.min(cursor, field.getValue().length()));
        field.setHighlightPos(Math.min(selectionOther, field.getValue().length()));
        field.setFocused(focused);
    }

    /**
     * Select all text of the given field, with the cursor at the end, so that typing replaces the text.
     * @param field A text field.
     */
    public static void selectAll(EditBox field) {
        field.setCursorPosition(field.getValue().length());
        field.setHighlightPos(0);
    }
}
