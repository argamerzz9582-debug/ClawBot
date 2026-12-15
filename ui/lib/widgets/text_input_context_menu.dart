import 'package:flutter/material.dart';
import 'package:ui/services/assists_core_service.dart';

/// Text Context Menu
/// 
/// Supports both editable and read-only modes:
///- Editable mode: display full selection/cut/copy/paste
///- Read-Only Mode: Displays only all-selection/copying
class TextInputContextMenu extends StatelessWidget {
  final EditableTextState editableTextState;
  
  //Whether it is a read-only mode
  /// 
  ///- true: Displays only all-selection and replication (for SelectableText)
  ///- false: Shows full selection/cut/copy/paste (for TextField)
  final bool readOnly;
  
  const TextInputContextMenu({
    super.key, 
    required this.editableTextState,
    this.readOnly = false,
  });

  @override
  Widget build(BuildContext context) {
    return AdaptiveTextSelectionToolbar.buttonItems(
      anchors: editableTextState.contextMenuAnchors,
      buttonItems: [
        if (editableTextState.textEditingValue.text.isNotEmpty)
          ContextMenuButtonItem(
            label: 'Select all',
            onPressed: () {
              editableTextState.selectAll(SelectionChangedCause.toolbar);
            },
          ),
        if (!readOnly && !editableTextState.textEditingValue.selection.isCollapsed)
          ContextMenuButtonItem(
            label: 'Cut',
            onPressed: () {
              final selection = editableTextState.textEditingValue.selection;
              final selectedText = selection.textInside(editableTextState.textEditingValue.text);
              try {
                AssistsMessageService.copyToClipboard(selectedText);
                final newText = selection.textBefore(editableTextState.textEditingValue.text) +
                    selection.textAfter(editableTextState.textEditingValue.text);
                final newSelection = TextSelection.collapsed(offset: selection.start);
                editableTextState.userUpdateTextEditingValue(
                  editableTextState.textEditingValue.copyWith(text: newText, selection: newSelection),
                  SelectionChangedCause.toolbar,
                );
                editableTextState.hideToolbar();
              } catch (e) {
                debugPrint('assistCore cut failed: $e');
              }
            },
          ),
        if (!editableTextState.textEditingValue.selection.isCollapsed)
          ContextMenuButtonItem(
            label: 'Copy',
            onPressed: () {
              final selection = editableTextState.textEditingValue.selection;
              final selectedText = selection.textInside(editableTextState.textEditingValue.text);
              try {
                AssistsMessageService.copyToClipboard(selectedText);
                editableTextState.hideToolbar();
              } catch (e) {
                debugPrint('assistCore copy failed: $e');
              }
            },
          ),
        if (!readOnly)
          ContextMenuButtonItem(
            label: 'Paste',
            onPressed: () async {
            final value = editableTextState.textEditingValue;
            final selection = value.selection.isValid
                ? value.selection
                : TextSelection.collapsed(offset: value.text.length);

            String? pasteText;
            try {
              pasteText = await AssistsMessageService.getClipboardText();
            } catch (e) {
              debugPrint('assistCore paste failed: $e');
            }

            if (pasteText != null && pasteText.isNotEmpty) {
              final newText = selection.textBefore(value.text) + pasteText + selection.textAfter(value.text);
              final newSelection = TextSelection.collapsed(
                offset: selection.start + pasteText.length,
              );
              editableTextState.userUpdateTextEditingValue(
                value.copyWith(text: newText, selection: newSelection),
                SelectionChangedCause.toolbar,
              );
            } else {
              debugPrint('assistCore paste empty');
            }

            editableTextState.hideToolbar();
          },
        ),
      ],
    );
  }
}