import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';

//Lightweight Event Bus: The OSS version only retains the basic broadcast capability.
class EventBus {
  static final EventBus _instance = EventBus._internal();
  factory EventBus() => _instance;
  EventBus._internal();

  final StreamController<Map<String, dynamic>> _eventController =
      StreamController<Map<String, dynamic>>.broadcast();

  Stream<Map<String, dynamic>> get events => _eventController.stream;

  void emit(Map<String, dynamic> event) {
    _eventController.add(event);
  }

  void dispose() {
    _eventController.close();
  }
}

final eventBusProvider = Provider<EventBus>((ref) {
  return EventBus();
});

//Compatible entry: Subscription and consumption of events, avoiding upper-level initialization link changes.
final eventListenerProvider = Provider<void>((ref) {
  final eventBus = ref.read(eventBusProvider);
  eventBus.events.listen((event) {
    // The OSS version does not handle the extension event, and retains the footprint to avoid unconsumpted broadcasts.
    // ignore: avoid_print
    print("eventBus listen: $event");
  });
});
