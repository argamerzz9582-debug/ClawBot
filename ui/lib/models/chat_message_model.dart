import 'dart:collection';

import 'package:ui/models/chat_link_preview.dart';

// Only these model-owned collections prove that every nested map/list was
// detached and frozen. An external unmodifiable view may still have mutable
// children or a mutable backing collection, so it must be copied normally.
final class _MessageSnapshotMap extends UnmodifiableMapView<String, dynamic> {
  _MessageSnapshotMap(Map<dynamic, dynamic> source)
    : super({
        for (final entry in source.entries)
          entry.key.toString(): ChatMessageModel._freeze(entry.value),
      });
}

final class _MessageSnapshotList extends UnmodifiableListView<dynamic> {
  _MessageSnapshotList(List<dynamic> source)
    : super([for (final value in source) ChatMessageModel._freeze(value)]);
}

//The AI Chat Message Model
///
//Support for different types of messages: user messages, AI replies messages, and card type messages

//The Chat Message Model
class ChatMessageModel {
  //The message unique logo
  final String id;

  /// Message type: 1 = ordinary message, 2 = card message
  final int type;

  /// The sender: 1 = the user, 2 = AI, 3 = the system (card message)
  final int user;

  /// Content data (including text, cardData, id, etc.)
  final Map<String, dynamic>? content;

  //Whether it is the loading state
  final bool isLoading;

  //Whether it is the first slice (for streaming message persistence)
  final bool isFirst;

  //Whether it is an error message
  final bool isError;

  //Whether it is the state in the summary
  final bool isSummarizing;

  /// Native Stream Sort Metadata
  final Map<String, dynamic>? streamMeta;
  final Map<String, dynamic>? turnUsage;
  final String? reasoningContent;

  /// Creation time
  final DateTime createAt;

  ChatMessageModel({
    required this.id,
    required this.type,
    required this.user,
    Map<String, dynamic>? content,
    this.isLoading = false,
    this.isFirst = false,
    this.isError = false,
    this.isSummarizing = false,
    Map<String, dynamic>? streamMeta,
    Map<String, dynamic>? turnUsage,
    this.reasoningContent,
    DateTime? createAt,
  }) : content = _freezeMap(content),
       streamMeta = _freezeMap(streamMeta),
       turnUsage = _freezeMap(turnUsage),
       createAt = createAt ?? DateTime.now();

  // Immutable display data allows the channel to send only changed rows.
  static Map<String, dynamic>? _freezeMap(Map<String, dynamic>? value) {
    if (value == null || value is _MessageSnapshotMap) return value;
    return _MessageSnapshotMap(value);
  }

  static dynamic _freeze(dynamic value) => switch (value) {
    _MessageSnapshotMap() || _MessageSnapshotList() => value,
    Map value => _MessageSnapshotMap(value),
    List value => _MessageSnapshotList(value),
    _ => value,
  };

  /// Get text content
  String? get text {
    final value = content?['text'];
    return value == null ? null : value.toString();
  }

  /// Get card data
  Map<String, dynamic>? get cardData {
    final value = content?['cardData'];
    if (value is Map<String, dynamic>) {
      return value;
    }
    if (value is Map) {
      return _normalizeMap(value);
    }
    return null;
  }

  /// A bounded history preview whose original payload remains in native storage.
  bool get isHistoryPayloadOffloaded =>
      content?['historyPayloadOffloaded'] == true ||
      cardData?['historyPayloadOffloaded'] == true;

  List<Map<String, dynamic>> get historyPayloadAttachments {
    final raw = content?['attachments'];
    if (raw is! List) return const [];
    return raw
        .whereType<Map>()
        .where((item) => item['historyPayloadOffloaded'] == true)
        .map((item) => Map<String, dynamic>.from(item))
        .toList(growable: false);
  }

  /// Get content ID (for cards)
  String? get contentId {
    final value = content?['id'];
    return value == null ? null : value.toString();
  }

  /// Generate the ACP agent for this message. Old messages may be empty, and the rendering layer uses the generic Agent look.
  String? get agentId => _normalizeOptionalString(
    content?['agentId'] ?? cardData?['agentId'] ?? streamMeta?['agentId'],
  );

  String? get agentName => _normalizeOptionalString(
    content?['agentName'] ?? cardData?['agentName'] ?? streamMeta?['agentName'],
  );

  /// Canonical projected ACP identity. The legacy card/stream field names are
  /// read only as fallbacks so old conversations remain renderable.
  String? get runId => _normalizeOptionalString(
    streamMeta?['runId'] ??
        streamMeta?['parentTaskId'] ??
        cardData?['runId'] ??
        cardData?['taskID'] ??
        cardData?['taskId'],
  );

  String? get sessionId => _normalizeOptionalString(
    streamMeta?['sessionId'] ?? cardData?['sessionId'],
  );

  String? get turnId =>
      _normalizeOptionalString(streamMeta?['turnId'] ?? cardData?['turnId']);

  String? get itemId =>
      _normalizeOptionalString(streamMeta?['itemId'] ?? cardData?['itemId']);

  String? get toolCallId => _normalizeOptionalString(
    streamMeta?['toolCallId'] ?? cardData?['toolCallId'],
  );

  String? get cardId => _normalizeOptionalString(
    streamMeta?['cardId'] ?? cardData?['cardId'] ?? contentId,
  );

  /// Get the database ID (for local storage and rendering key)
  int? get dbId => _asNullableInt(content?['dbId']);

  List<ChatLinkPreview> get linkPreviews {
    final raw = content?['linkPreviews'];
    if (raw is! List) {
      return const <ChatLinkPreview>[];
    }
    return raw
        .whereType<Map>()
        .map((item) => Map<String, dynamic>.from(item.cast<String, dynamic>()))
        .map(ChatLinkPreview.fromJson)
        .toList();
  }

  //Created from JSON
  factory ChatMessageModel.fromJson(Map<String, dynamic> json) {
    final normalizedContent = _normalizeDynamic(json['content']);
    final normalizedType = _asNullableInt(json['type']) ?? 1;
    final normalizedUser = _asNullableInt(json['user']) ?? 1;
    final contentMap = normalizedContent is Map<String, dynamic>
        ? normalizedContent
        : null;
    return ChatMessageModel(
      id: json['id']?.toString() ?? '',
      type: normalizedType,
      user: normalizedUser,
      content: contentMap,
      isLoading: json['isLoading'] as bool? ?? false,
      isFirst: json['isFirst'] as bool? ?? false,
      isError: json['isError'] as bool? ?? false,
      isSummarizing: json['isSummarizing'] as bool? ?? false,
      streamMeta: _normalizeDynamic(json['streamMeta']) is Map<String, dynamic>
          ? _normalizeDynamic(json['streamMeta']) as Map<String, dynamic>
          : null,
      turnUsage: _normalizeDynamic(json['turnUsage']) is Map<String, dynamic>
          ? _normalizeDynamic(json['turnUsage']) as Map<String, dynamic>
          : null,
      reasoningContent: _normalizeOptionalString(
        json['reasoning_content'] ?? json['reasoningContent'],
      ),
      createAt: _parseCreateAt(json['createAt']),
    );
  }

  //Convert to JSON
  Map<String, dynamic> toJson() {
    return {
      'id': id,
      'type': type,
      'user': user,
      'content': content,
      'isLoading': isLoading,
      'isFirst': isFirst,
      'isError': isError,
      'isSummarizing': isSummarizing,
      if (streamMeta != null) 'streamMeta': streamMeta,
      if (turnUsage != null) 'turnUsage': turnUsage,
      if (reasoningContent != null) 'reasoning_content': reasoningContent,
      'createAt': createAt.toIso8601String(),
    };
  }

  /// Create messages sent by users
  factory ChatMessageModel.userMessage(String text, {String? id}) {
    final messageId = id ?? DateTime.now().millisecondsSinceEpoch.toString();
    return ChatMessageModel(
      id: messageId,
      type: 1, // Ordinary news.
      user: 1, // User
      content: {'text': text, 'id': messageId},
    );
  }

  //Creating an AI Reply
  factory ChatMessageModel.assistantMessage(
    String text, {
    String? id,
    bool isLoading = false,
    String? reasoningContent,
  }) {
    final messageId = id ?? DateTime.now().millisecondsSinceEpoch.toString();
    return ChatMessageModel(
      id: messageId,
      type: 1, // Ordinary news.
      user: 2, // AI
      content: {'text': text, 'id': messageId},
      isLoading: isLoading,
      reasoningContent: _normalizeOptionalString(reasoningContent),
    );
  }

  //Creating a Card Message
  factory ChatMessageModel.cardMessage(
    Map<String, dynamic> cardData, {
    String? id,
    Map<String, dynamic>? streamMeta,
  }) {
    final messageId = id ?? DateTime.now().millisecondsSinceEpoch.toString();
    return ChatMessageModel(
      id: messageId,
      type: 2, // Card message
      user: 3, // System
      content: {'cardData': cardData, 'id': messageId},
      streamMeta: streamMeta,
    );
  }

  //Copy messages and update fields (for streaming updates)
  ChatMessageModel copyWith({
    String? id,
    int? type,
    int? user,
    Map<String, dynamic>? content,
    bool? isLoading,
    bool? isFirst,
    bool? isError,
    bool? isSummarizing,
    Map<String, dynamic>? streamMeta,
    Map<String, dynamic>? turnUsage,
    String? reasoningContent,
    DateTime? createAt,
  }) {
    return ChatMessageModel(
      id: id ?? this.id,
      type: type ?? this.type,
      user: user ?? this.user,
      content: content ?? this.content,
      isLoading: isLoading ?? this.isLoading,
      isFirst: isFirst ?? this.isFirst,
      isError: isError ?? this.isError,
      isSummarizing: isSummarizing ?? this.isSummarizing,
      streamMeta: streamMeta ?? this.streamMeta,
      turnUsage: turnUsage ?? this.turnUsage,
      reasoningContent: reasoningContent ?? this.reasoningContent,
      createAt: createAt ?? this.createAt,
    );
  }

  static int? _asNullableInt(dynamic raw) {
    if (raw is int) return raw;
    if (raw is num) {
      final asDouble = raw.toDouble();
      if (asDouble.isFinite && asDouble == asDouble.truncateToDouble()) {
        return raw.toInt();
      }
      return null;
    }
    if (raw is String) {
      final trimmed = raw.trim();
      final parsedInt = int.tryParse(trimmed);
      if (parsedInt != null) {
        return parsedInt;
      }
      final parsedDouble = double.tryParse(trimmed);
      if (parsedDouble != null &&
          parsedDouble.isFinite &&
          parsedDouble == parsedDouble.truncateToDouble()) {
        return parsedDouble.toInt();
      }
    }
    return null;
  }

  static String? _normalizeOptionalString(dynamic raw) {
    final value = raw?.toString().trim() ?? '';
    return value.isEmpty ? null : value;
  }

  static DateTime _parseCreateAt(dynamic raw) {
    if (raw is DateTime) {
      return raw;
    }
    if (raw is num) {
      return DateTime.fromMillisecondsSinceEpoch(raw.toInt());
    }
    if (raw is String) {
      final trimmed = raw.trim();
      if (trimmed.isEmpty) {
        return DateTime.now();
      }
      final parsedDateTime = DateTime.tryParse(trimmed);
      if (parsedDateTime != null) {
        return parsedDateTime;
      }
      final millis = int.tryParse(trimmed);
      if (millis != null) {
        return DateTime.fromMillisecondsSinceEpoch(millis);
      }
    }
    return DateTime.now();
  }

  static Map<String, dynamic> _normalizeMap(Map<dynamic, dynamic> source) {
    return source.map(
      (key, value) => MapEntry(key.toString(), _normalizeDynamic(value)),
    );
  }

  static dynamic _normalizeDynamic(dynamic value) {
    if (value is Map<String, dynamic>) {
      return value.map(
        (key, nestedValue) => MapEntry(key, _normalizeDynamic(nestedValue)),
      );
    }
    if (value is Map) {
      return _normalizeMap(value);
    }
    if (value is List) {
      return value.map(_normalizeDynamic).toList();
    }
    if (value is double && value.isFinite) {
      final integral = value.toInt();
      if (value == integral.toDouble()) {
        return integral;
      }
    }
    return value;
  }
}
