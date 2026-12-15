import 'package:flutter/material.dart';
import 'package:ui/widgets/clawbot_segmented_slider.dart';
import 'package:ui/widgets/clawbot_glass.dart';
import 'package:flutter/cupertino.dart';
import 'package:ui/models/scheduled_task.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';
import 'package:ui/widgets/settings_ui.dart';
import 'package:ui/widgets/settings_detail_sheet.dart';
import 'package:ui/widgets/clawbot_circle_button.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';

/// Timed task configuration bottom pop-up window
class ScheduleTaskSheet extends StatefulWidget {
  /// Existing timed tasks (for editing)
  final ScheduledTask existingTask;

  const ScheduleTaskSheet({super.key, required this.existingTask});

  @override
  State<ScheduleTaskSheet> createState() => _ScheduleTaskSheetState();

  /// Displays the timing task configuration pop-up window
  static Future<ScheduledTask?> show({
    required BuildContext context,
    required ScheduledTask existingTask,
  }) {
    return showSettingsDetailSheet<ScheduledTask>(
      context: context,
      isScrollControlled: true,
      builder: (context) => ScheduleTaskSheet(existingTask: existingTask),
    );
  }
}

class _ScheduleTaskSheetState extends State<ScheduleTaskSheet> {
  /// Currently selected tab index (0: fixed time, 1: countdown)
  int _selectedTabIndex = 0;

  //Whether it is repeated daily
  bool _repeatDaily = false;

  /// Fixed time
  TimeOfDay _selectedTime = TimeOfDay.now();

  //Countdown minutes.
  int _countdownMinutes = 30;

  /// PageController for tab switching
  late PageController _pageController;

  @override
  void initState() {
    super.initState();

    final task = widget.existingTask;
    _selectedTabIndex = task.type == ScheduledTaskType.fixedTime ? 0 : 1;
    _repeatDaily = task.repeatDaily;

    if (task.type == ScheduledTaskType.fixedTime && task.fixedTime != null) {
      final parts = task.fixedTime!.split(':');
      if (parts.length == 2) {
        _selectedTime = TimeOfDay(
          hour: int.tryParse(parts[0]) ?? 0,
          minute: int.tryParse(parts[1]) ?? 0,
        );
      }
    } else if (task.type == ScheduledTaskType.countdown) {
      _countdownMinutes = task.countdownMinutes ?? 30;
    }

    _pageController = PageController(initialPage: _selectedTabIndex);
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final textScaler = MediaQuery.textScalerOf(context);
    final pickerHeight =
        (textScaler.scale(36) * 1.35 + textScaler.scale(15) * 1.35 + 40)
            .clamp(200.0, double.infinity)
            .toDouble();
    return SettingsDetailSheet(
      title: 'Set scheduled task',
      headerAction: ClawBotCircleButton(
        key: const ValueKey('schedule-task-close'),
        icon: LucideIcons.x,
        size: 40,
        tapTargetSize: MaterialTapTargetSize.padded,
        tooltip: MaterialLocalizations.of(context).closeButtonTooltip,
        onPressed: () => Navigator.pop(context),
      ),
      body: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: palette.surfaceSecondary,
              borderRadius: BorderRadius.circular(12),
            ),
            child: Row(
              children: [
                Icon(LucideIcons.clock, size: 20, color: palette.accentPrimary),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    widget.existingTask.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(fontSize: 15, color: palette.textPrimary),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 20),
          _buildTabSelector(),
          const SizedBox(height: 12),
          SizedBox(
            height: pickerHeight,
            child: PageView(
              controller: _pageController,
              onPageChanged: (index) {
                setState(() => _selectedTabIndex = index);
              },
              children: [_buildFixedTimeTab(), _buildCountdownTab()],
            ),
          ),
          if (_selectedTabIndex == 0)
            Row(
              children: [
                Expanded(
                  child: Text(
                    'Repeat daily',
                    style: TextStyle(fontSize: 15, color: palette.textPrimary),
                  ),
                ),
                const SizedBox(width: 12),
                ClawBotSettingsSwitch(
                  value: _repeatDaily,
                  onToggle: (value) => setState(() => _repeatDaily = value),
                ),
              ],
            ),
        ],
      ),
      footer: SizedBox(
        width: double.infinity,
        child: ElevatedButton(
          key: const ValueKey('schedule-task-confirm'),
          onPressed: _onConfirm,
          style: ElevatedButton.styleFrom(
            minimumSize: const Size(0, 48),
            padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
            backgroundColor: palette.accentPrimary,
            foregroundColor: Theme.of(context).colorScheme.onPrimary,
            shape: const StadiumBorder(),
            elevation: 0,
          ),
          child: Text(
            LegacyTextLocalizer.localize('Confirm'),
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w500),
          ),
        ),
      ),
    );
  }

  Widget _buildTabSelector() => ClawBotSegmentedSlider<int>(
    keyPrefix: 'schedule-time-mode',
    value: _selectedTabIndex,
    options: [
      ClawBotSegmentedOption(
        value: 0,
        label: 'Fixed time',
      ),
      ClawBotSegmentedOption(
        value: 1,
        label: 'Countdown',
      ),
    ],
    onChanged: (index) {
      if (_selectedTabIndex == index) return;
      setState(() => _selectedTabIndex = index);
      _pageController.animateToPage(
        index,
        duration: const Duration(milliseconds: 300),
        curve: Curves.easeInOut,
      );
    },
  );

  //Build a fixed-time selection
  Widget _buildFixedTimeTab() {
    final palette = context.clawbotPalette;
    return SizedBox(
      height: 200,
      child: CupertinoTheme(
        data: CupertinoThemeData(
          brightness: context.isDarkTheme ? Brightness.dark : Brightness.light,
          primaryColor: palette.accentPrimary,
          textTheme: CupertinoTextThemeData(
            dateTimePickerTextStyle: TextStyle(
              fontSize: 26, // Increase the font.
              color: palette.textPrimary,
            ),
          ),
        ),
        child: CupertinoDatePicker(
          backgroundColor: palette.surfacePrimary,
          mode: CupertinoDatePickerMode.time,
          initialDateTime: DateTime(
            DateTime.now().year,
            DateTime.now().month,
            DateTime.now().day,
            _selectedTime.hour,
            _selectedTime.minute,
          ),
          onDateTimeChanged: (DateTime newDateTime) {
            setState(() {
              _selectedTime = TimeOfDay.fromDateTime(newDateTime);
            });
          },
          use24hFormat: true,
          itemExtent: 40, // Increased height
        ),
      ),
    );
  }

  /// Build Countdown Choices
  Widget _buildCountdownTab() {
    final palette = context.clawbotPalette;
    return Center(
      child: Row(
        children: [
          _buildCountdownButton(
            icon: LucideIcons.minus,
            tooltip: 'Subtract 5 minutes',
            onTap: _countdownMinutes > 5
                ? () => setState(() => _countdownMinutes -= 5)
                : null,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: TextButton(
              key: const ValueKey('schedule-countdown-input'),
              onPressed: _showCountdownInputDialog,
              style: TextButton.styleFrom(
                padding: const EdgeInsets.symmetric(
                  horizontal: 12,
                  vertical: 16,
                ),
                backgroundColor: palette.surfaceSecondary,
                foregroundColor: palette.textPrimary,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(16),
                ),
              ),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  FittedBox(
                    fit: BoxFit.scaleDown,
                    child: Text(
                      _formatCountdown(_countdownMinutes),
                      style: TextStyle(
                        fontSize: 36,
                        fontWeight: FontWeight.w300,
                        color: palette.textPrimary,
                      ),
                    ),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    'Execute after',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontSize: 15,
                      color: palette.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(width: 12),
          _buildCountdownButton(
            icon: LucideIcons.plus,
            tooltip: 'Add 5 minutes',
            onTap: _countdownMinutes < 1440
                ? () => setState(() => _countdownMinutes += 5)
                : null,
          ),
        ],
      ),
    );
  }

  /// Display the countdown input dialog
  Future<void> _showCountdownInputDialog() async {
    final minutes = await showClawBotGlassCardSheet<int>(
      context: context,
      useRootNavigator: false,
      builder: (_) => _CountdownInputDialog(initialMinutes: _countdownMinutes),
    );

    if (!mounted || minutes == null) return;
    setState(() {
      _countdownMinutes = minutes;
    });
  }

  /// Format the countdown display
  String _formatCountdown(int minutes) {
    if (minutes >= 60) {
      final hours = minutes ~/ 60;
      final mins = minutes % 60;
      if (mins > 0) {
        return '${hours}h ${mins}m';
      }
      return '${hours}h';
    }
    return '${minutes}m';
  }

  /// Uses the shared glass control for touch, focus and keyboard activation.
  Widget _buildCountdownButton({
    required IconData icon,
    required String tooltip,
    required VoidCallback? onTap,
  }) => ClawBotCircleButton(
    icon: icon,
    tooltip: tooltip,
    size: 40,
    tapTargetSize: MaterialTapTargetSize.padded,
    foregroundColor: context.clawbotPalette.accentPrimary,
    onPressed: onTap,
  );

  /// Confirmation of creation of timed tasks
  void _onConfirm() {
    final task = ScheduledTask(
      id: widget.existingTask.id,
      title: widget.existingTask.title,
      targetKind: 'subagent',
      subagentConversationId: widget.existingTask.subagentConversationId,
      parentConversationId: widget.existingTask.parentConversationId,
      parentConversationMode: widget.existingTask.parentConversationMode,
      subagentPrompt: widget.existingTask.subagentPrompt,
      notificationEnabled: widget.existingTask.notificationEnabled,
      type: _selectedTabIndex == 0
          ? ScheduledTaskType.fixedTime
          : ScheduledTaskType.countdown,
      fixedTime: _selectedTabIndex == 0
          ? '${_selectedTime.hour.toString().padLeft(2, '0')}:${_selectedTime.minute.toString().padLeft(2, '0')}'
          : null,
      countdownMinutes: _selectedTabIndex == 1 ? _countdownMinutes : null,
      repeatDaily: _repeatDaily,
      isEnabled: true,
      createdAt: widget.existingTask.createdAt,
    );

    // Calculate the next execution time
    final taskWithNextTime = task.copyWith(
      nextExecutionTime: task.calculateNextExecutionTime(),
    );

    Navigator.pop(context, taskWithNextTime);
  }
}

class _CountdownInputDialog extends StatefulWidget {
  const _CountdownInputDialog({required this.initialMinutes});

  final int initialMinutes;

  @override
  State<_CountdownInputDialog> createState() => _CountdownInputDialogState();
}

class _CountdownInputDialogState extends State<_CountdownInputDialog> {
  late final TextEditingController _controller;
  final FocusNode _focusNode = FocusNode();
  String? _errorText;

  @override
  void initState() {
    super.initState();
    _controller = TextEditingController(text: widget.initialMinutes.toString());
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) {
        _focusNode.requestFocus();
      }
    });
  }

  @override
  void dispose() {
    _focusNode.dispose();
    _controller.dispose();
    super.dispose();
  }

  void _close([int? value]) {
    _focusNode.unfocus();
    Navigator.of(context).pop(value);
  }

  void _submit() {
    final minutes = int.tryParse(_controller.text.trim());
    if (minutes == null || minutes <= 0 || minutes > 1440) {
      setState(() {
        _errorText = 'Enter minutes between 1 and 1440';
      });
      return;
    }
    _close(minutes);
  }

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final inputBorder = OutlineInputBorder(
      borderSide: BorderSide(color: palette.borderStrong),
    );
    final focusedInputBorder = OutlineInputBorder(
      borderSide: BorderSide(color: palette.accentPrimary),
    );
    return PopScope(
      canPop: true,
      onPopInvokedWithResult: (didPop, _) {
        if (didPop) _focusNode.unfocus();
      },
      child: ClawBotGlassAlertDialog(
        backgroundColor: palette.surfacePrimary,
        surfaceTintColor: Colors.transparent,
        title: Text(
          'Set countdown',
          style: TextStyle(color: palette.textPrimary),
        ),
        content: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Expanded(
              child: TextField(
                controller: _controller,
                focusNode: _focusNode,
                keyboardType: TextInputType.number,
                style: TextStyle(color: palette.textPrimary),
                decoration: InputDecoration(
                  suffixText: 'min',
                  suffixStyle: TextStyle(color: palette.textSecondary),
                  border: inputBorder,
                  enabledBorder: inputBorder,
                  focusedBorder: focusedInputBorder,
                  errorBorder: inputBorder.copyWith(
                    borderSide: const BorderSide(color: Colors.redAccent),
                  ),
                  focusedErrorBorder: focusedInputBorder.copyWith(
                    borderSide: const BorderSide(color: Colors.redAccent),
                  ),
                  errorText: _errorText,
                ),
                onChanged: (_) {
                  if (_errorText != null) {
                    setState(() {
                      _errorText = null;
                    });
                  }
                },
                onSubmitted: (_) => _submit(),
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => _close(),
            child: Text('Cancel'),
          ),
          TextButton(
            onPressed: _submit,
            child: Text('OK'),
          ),
        ],
      ),
    );
  }
}
