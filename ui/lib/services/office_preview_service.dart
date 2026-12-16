import 'package:flutter/services.dart';

class ClawBotOfficePreviewData {
  final String kindLabel;
  final String summary;
  final List<ClawBotOfficePreviewSection> sections;
  final bool truncated;

  const ClawBotOfficePreviewData({
    required this.kindLabel,
    required this.summary,
    required this.sections,
    this.truncated = false,
  });
}

class ClawBotOfficePreviewSection {
  final String title;
  final String? subtitle;
  final List<String> lines;
  final List<List<String>> tableRows;

  const ClawBotOfficePreviewSection({
    required this.title,
    this.subtitle,
    this.lines = const <String>[],
    this.tableRows = const <List<String>>[],
  });

  bool get hasTable => tableRows.isNotEmpty;
}

/// The host reads ZIP/XML data; Flutter only maps it to the existing preview UI.
class ClawBotOfficePreviewService {
  static const MethodChannel _channel = MethodChannel(
    'com.clawbot.ai/file_save',
  );

  static Future<ClawBotOfficePreviewData> loadPreview({
    required String path,
    required String previewKind,
  }) async {
    try {
      final payload = await _channel.invokeMapMethod<String, dynamic>(
        'loadOfficePreview',
        {'path': path, 'previewKind': previewKind},
      );
      if (payload == null) {
        throw StateError('Office preview failed');
      }
      final sections = (payload['sections'] as List).cast<Map>();
      return switch (previewKind) {
        'office_word' => ClawBotOfficePreviewData(
          kindLabel: 'Word Preview',
          summary: 'Extracted ${(sections.single['lines'] as List).length} paragraphs in total',
          sections: [
            ClawBotOfficePreviewSection(
              title: 'Body',
              subtitle: 'Scroll to view extracted document content',
              lines: _lines(sections.single),
            ),
          ],
        ),
        'office_sheet' => ClawBotOfficePreviewData(
          kindLabel: 'Excel Preview',
          summary: 'Extracted ${sections.length} worksheets in total',
          sections: [
            for (var index = 0; index < sections.length; index++)
              _sheetSection(sections[index], index),
          ],
        ),
        'office_slide' => ClawBotOfficePreviewData(
          kindLabel: 'PowerPoint Preview',
          summary: 'Extracted ${sections.length} slides in total',
          sections: [
            for (var index = 0; index < sections.length; index++)
              ClawBotOfficePreviewSection(
                title: 'Slide ${index + 1}',
                lines: _lines(sections[index]).isEmpty
                    ? ['No extractable text on this slide']
                    : _lines(sections[index]),
              ),
          ],
        ),
        _ => throw StateError(
          'This Office file type is not supported',
        ),
      };
    } on PlatformException catch (error) {
      final detail = error.message ?? '';
      throw StateError(switch (error.code) {
        'OFFICE_UNSUPPORTED' => 'This Office file type is not supported',
        'OFFICE_MISSING_ENTRY' => 'File missing: $detail',
        'OFFICE_EMPTY_WORD' => 'No previewable Word text content found',
        'OFFICE_EMPTY_SHEETS' => 'No previewable Excel worksheet content found',
        'OFFICE_EMPTY_SLIDES' => 'No previewable PowerPoint slides found',
        'OFFICE_XML_ERROR' => 'Failed to parse Office file structure: $detail',
        _ => 'Office file preview failed: $detail',
      });
    }
  }

  static ClawBotOfficePreviewSection _sheetSection(Map section, int index) {
    final title = section['title'] as String? ?? '';
    final rows = (section['tableRows'] as List)
        .map((row) => (row as List).cast<String>())
        .toList(growable: false);
    return ClawBotOfficePreviewSection(
      title: title.isEmpty
          ? 'Sheet ${index + 1}'
          : title,
      subtitle: rows.isEmpty
          ? 'No cell content extracted'
          : 'Extracted ${rows.length} rows in total',
      lines: rows.isEmpty
          ? ['No previewable text in this worksheet']
          : const [],
      tableRows: rows,
    );
  }

  static List<String> _lines(Map section) =>
      (section['lines'] as List).cast<String>();
}
