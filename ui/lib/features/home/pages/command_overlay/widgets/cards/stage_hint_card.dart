import 'dart:async';
import 'package:flutter/material.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';
import './bot_status.dart';

/// Stage prompt card components
/// Prompt copy for displaying multi-stage calls (e.g., "Identifying your type of need...", "In Planning Tasks...")
class StageHintCard extends StatefulWidget {
  /// Prompt copy
  final String hint;

  /// Stage start time (for calculating time-consuming)
  final DateTime? startTime;

  const StageHintCard({
    super.key,
    required this.hint,
    this.startTime,
  });

  @override
  State<StageHintCard> createState() => _StageHintCardState();
}

class _StageHintCardState extends State<StageHintCard> {
  Timer? _timer;
  int _elapsedSeconds = 0;

  @override
  void initState() {
    super.initState();
    if (widget.startTime != null) {
      _startTimer();
    }
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  void _startTimer() {
    _timer?.cancel();
    _timer = Timer.periodic(const Duration(seconds: 1), (timer) {
      if (widget.startTime != null) {
        setState(() {
          _elapsedSeconds = DateTime.now().difference(widget.startTime!).inSeconds;
        });
      }
    });
  }

  String _formatTime(int seconds) {
    if (seconds < 60) {
      return LegacyTextLocalizer.localize('$seconds seconds');
    } else {
      final minutes = seconds ~/ 60;
      final remainingSeconds = seconds % 60;
      return LegacyTextLocalizer.localize('$minutes in $remainingSeconds seconds');
    }
  }

  @override
  Widget build(BuildContext context) {
    return BotStatus(
      status: BotStatusType.hint,
      hintText: LegacyTextLocalizer.localize(widget.hint),
      costTime: _elapsedSeconds > 0 ? _formatTime(_elapsedSeconds) : null,
    );
  }
}
