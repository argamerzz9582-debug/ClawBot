import 'message.dart';

/// Page message result model
class PagedMessagesResult {
  final List<Message> messages;
  final bool hasNextPage;

  PagedMessagesResult({
    required this.messages,
    required this.hasNextPage,
  });

  //Creating a PagedMessagesResult instance from Map
  factory PagedMessagesResult.fromMap(Map<dynamic, dynamic> map) {
    final List<dynamic> messagesList = map['messageList'] as List<dynamic>;
    final List<Message> messages = messagesList
        .map((messageMap) => Message.fromMap(messageMap as Map<dynamic, dynamic>))
        .toList();

    return PagedMessagesResult(
      messages: messages,
      hasNextPage: map['hasMore'] as bool,
    );
  }

  //Convert PagedMessagesResult to Map
  Map<String, dynamic> toMap() {
    return {
      'messages': messages.map((message) => message.toMap()).toList(),
      'hasNextPage': hasNextPage,
    };
  }

  @override
  String toString() {
    return 'PagedMessagesResult(messages: $messages, hasNextPage: $hasNextPage)';
  }
}