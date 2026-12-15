import 'package:flutter_test/flutter_test.dart';
import 'package:ui/services/clawbot_link_event_formatter.dart';

void main() {
  test('formats a valid notification timestamp as local hour and minute', () {
    final timestamp = DateTime(2026, 8, 6, 9, 7).millisecondsSinceEpoch;

    expect(formatClawBotLinkNotificationTime(timestamp), '09:07');
  });

  test('does not invent a time for malformed or out-of-range metadata', () {
    expect(formatClawBotLinkNotificationTime(null), isEmpty);
    expect(formatClawBotLinkNotificationTime('not-a-timestamp'), isEmpty);
    expect(formatClawBotLinkNotificationTime(double.nan), isEmpty);
    expect(formatClawBotLinkNotificationTime(10e30), isEmpty);
  });
}
