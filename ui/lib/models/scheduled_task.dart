
/// Timed task type
enum ScheduledTaskType {
  /// Fixed time (e.g. 8:00 per day)
  fixedTime,

  //Countdown (if 30 minutes later)
  countdown,
}

//Timed task model
class ScheduledTask {
  //The unique identifier
  final String id;

  /// The mission title
  final String title;

  //Type of target: subagent
  final String targetKind;

  /// Old subagent fixed thread conversationId, only compatible backfill after upgrade
  final String? subagentConversationId;

  /// subagent The main session where the timed task is generated
  final String? parentConversationId;

  /// Main session mode
  final String? parentConversationMode;

  /// subagent task prompt
  final String? subagentPrompt;

  /// Notification of completion of execution
  final bool notificationEnabled;

  /// Timed task type
  final ScheduledTaskType type;

  /// Fixed time (valid only if the type is fixedTime)
  //Format: "HH:mm"
  final String? fixedTime;

  //Countdown minutes (only if the type is countdown)
  final int? countdownMinutes;

  //Whether it is repeated daily
  final bool repeatDaily;

  /// Whether to activate
  final bool isEnabled;

  /// Creation time
  final int createdAt;

  /// Next execution time (millisecond timestamp)
  final int? nextExecutionTime;

  ScheduledTask({
    required this.id,
    required this.title,
    this.targetKind = 'subagent',
    this.subagentConversationId,
    this.parentConversationId,
    this.parentConversationMode,
    this.subagentPrompt,
    this.notificationEnabled = true,
    required this.type,
    this.fixedTime,
    this.countdownMinutes,
    this.repeatDaily = false,
    this.isEnabled = true,
    required this.createdAt,
    this.nextExecutionTime,
  });

  //Created from JSON
  factory ScheduledTask.fromJson(Map<String, dynamic> json) {
    final targetKindFromJson = json['targetKind'] as String? ?? '';

    return ScheduledTask(
      id: json['id'] as String,
      title: json['title'] as String,
      targetKind: targetKindFromJson,
      subagentConversationId: json['subagentConversationId'] as String?,
      parentConversationId:
          (json['parentConversationId'] ?? json['parentConversationID'])
              ?.toString(),
      parentConversationMode: json['parentConversationMode'] as String?,
      subagentPrompt: json['subagentPrompt'] as String?,
      notificationEnabled: json['notificationEnabled'] as bool? ?? true,
      type: ScheduledTaskType.values.firstWhere(
        (e) => e.name == json['type'],
        orElse: () => ScheduledTaskType.fixedTime,
      ),
      fixedTime: json['fixedTime'] as String?,
      countdownMinutes: json['countdownMinutes'] as int?,
      repeatDaily: json['repeatDaily'] as bool? ?? false,
      isEnabled: json['isEnabled'] as bool? ?? true,
      // Older native-created tasks omitted this field. Preserve those tasks
      // with a stable unknown timestamp instead of dropping the entire list.
      createdAt: (json['createdAt'] as num?)?.toInt() ?? 0,
      nextExecutionTime: json['nextExecutionTime'] as int?,
    );
  }

  //Convert to JSON
  Map<String, dynamic> toJson() {
    return {
      'id': id,
      'title': title,
      'targetKind': targetKind,
      'subagentConversationId': subagentConversationId,
      'parentConversationId': parentConversationId,
      'parentConversationMode': parentConversationMode,
      'subagentPrompt': subagentPrompt,
      'notificationEnabled': notificationEnabled,
      'type': type.name,
      'fixedTime': fixedTime,
      'countdownMinutes': countdownMinutes,
      'repeatDaily': repeatDaily,
      'isEnabled': isEnabled,
      'createdAt': createdAt,
      'nextExecutionTime': nextExecutionTime,
    };
  }

  //Copy and modify
  ScheduledTask copyWith({
    String? id,
    String? title,
    String? targetKind,
    String? subagentConversationId,
    String? parentConversationId,
    String? parentConversationMode,
    String? subagentPrompt,
    bool? notificationEnabled,
    ScheduledTaskType? type,
    String? fixedTime,
    int? countdownMinutes,
    bool? repeatDaily,
    bool? isEnabled,
    int? createdAt,
    int? nextExecutionTime,
  }) {
    return ScheduledTask(
      id: id ?? this.id,
      title: title ?? this.title,
      targetKind: targetKind ?? this.targetKind,
      subagentConversationId:
          subagentConversationId ?? this.subagentConversationId,
      parentConversationId: parentConversationId ?? this.parentConversationId,
      parentConversationMode:
          parentConversationMode ?? this.parentConversationMode,
      subagentPrompt: subagentPrompt ?? this.subagentPrompt,
      notificationEnabled: notificationEnabled ?? this.notificationEnabled,
      type: type ?? this.type,
      fixedTime: fixedTime ?? this.fixedTime,
      countdownMinutes: countdownMinutes ?? this.countdownMinutes,
      repeatDaily: repeatDaily ?? this.repeatDaily,
      isEnabled: isEnabled ?? this.isEnabled,
      createdAt: createdAt ?? this.createdAt,
      nextExecutionTime: nextExecutionTime ?? this.nextExecutionTime,
    );
  }

  //Calculate the next execution time
  int calculateNextExecutionTime() {
    final now = DateTime.now();

    if (type == ScheduledTaskType.countdown) {
      // Countdown Type: Current Time + Countdown Minutes
      return now
          .add(Duration(minutes: countdownMinutes ?? 0))
          .millisecondsSinceEpoch;
    } else {
      // Fixed time type
      if (fixedTime == null) return now.millisecondsSinceEpoch;

      final parts = fixedTime!.split(':');
      if (parts.length != 2) return now.millisecondsSinceEpoch;

      final hour = int.tryParse(parts[0]) ?? 0;
      final minute = int.tryParse(parts[1]) ?? 0;

      var scheduledDateTime = DateTime(
        now.year,
        now.month,
        now.day,
        hour,
        minute,
      );

      // If today's time is over, set it to tomorrow.
      if (scheduledDateTime.isBefore(now)) {
        scheduledDateTime = scheduledDateTime.add(const Duration(days: 1));
      }

      return scheduledDateTime.millisecondsSinceEpoch;
    }
  }

  /// Get the time text displayed
  String getDisplayTimeText() {
    if (type == ScheduledTaskType.countdown) {
      final minutes = countdownMinutes ?? 0;
      if (minutes >= 60) {
        final hours = minutes ~/ 60;
        final mins = minutes % 60;
        if (mins > 0) {
          return 'In ${hours}h ${mins}m';
        }
        return 'In ${hours}h';
      }
      return 'In ${minutes}m';
    } else {
      return fixedTime ?? '--:--';
    }
  }

  /// Get the display text for the next execution time
  String getNextExecutionTimeText() {
    if (nextExecutionTime == null) return 'Not set';
    final nextTime = DateTime.fromMillisecondsSinceEpoch(nextExecutionTime!);
    final diff = nextTime.difference(DateTime.now());
    if (diff.isNegative) return 'Expired';
    if (diff.inDays > 0) return 'In ${diff.inDays}d';
    if (diff.inHours > 0) return 'In ${diff.inHours}h';
    if (diff.inMinutes > 0) return 'In ${diff.inMinutes}m';
    return 'Starting soon';
  }

  @override
  String toString() {
    return 'ScheduledTask(id: $id, title: $title, targetKind: $targetKind, type: $type, fixedTime: $fixedTime, countdownMinutes: $countdownMinutes, repeatDaily: $repeatDaily)';
  }
}
