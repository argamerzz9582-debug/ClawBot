import 'dart:async';
import 'dart:convert';

import 'package:ui/models/scheduled_task.dart';
import 'package:ui/services/storage_service.dart';

//Timed Task Storage Service
class ScheduledTaskStorageService {
  static const String _scheduledTasksKey = 'scheduled_tasks';
  static final StreamController<List<ScheduledTask>>
  _scheduledTasksChangedController =
      StreamController<List<ScheduledTask>>.broadcast();

  static Stream<List<ScheduledTask>> get scheduledTasksChangedStream =>
      _scheduledTasksChangedController.stream;

  //Save all timed tasks
  static Future<bool> saveScheduledTasks(List<ScheduledTask> tasks) async {
    try {
      final jsonList = tasks.map((task) => jsonEncode(task.toJson())).toList();
      final saved = await StorageService.setStringList(
        _scheduledTasksKey,
        jsonList,
      );
      if (saved) {
        _notifyScheduledTasksChanged(tasks);
      }
      return saved;
    } catch (e) {
      print('Save timed task failure: $e');
      return false;
    }
  }

  //Load all timed tasks
  static Future<List<ScheduledTask>> loadScheduledTasks() async {
    return loadScheduledTasksSync();
  }

  /// Sync read cached timed tasks for page first frame recovery.
  static List<ScheduledTask> loadScheduledTasksSync() {
    try {
      final jsonList = StorageService.getStringList(_scheduledTasksKey);

      if (jsonList == null || jsonList.isEmpty) {
        return [];
      }

      return jsonList
          .map((jsonStr) {
            final json = jsonDecode(jsonStr) as Map<String, dynamic>;
            return ScheduledTask.fromJson(json);
          })
          .where(
            (task) =>
                task.targetKind == 'subagent' &&
                (task.subagentPrompt?.trim().isNotEmpty ?? false),
          )
          .toList();
    } catch (e) {
      print('Loading timed task failure: $e');
      return [];
    }
  }

  //Add a timed task
  static Future<bool> addScheduledTask(ScheduledTask task) async {
    try {
      final tasks = await loadScheduledTasks();

      // Check if the same task exists
      final existingIndex = tasks.indexWhere((t) => t.id == task.id);
      if (existingIndex != -1) {
        tasks[existingIndex] = task;
      } else {
        tasks.add(task);
      }

      return await saveScheduledTasks(tasks);
    } catch (e) {
      print('Add a timed task failure: $e');
      return false;
    }
  }

  /// Update the timed task
  static Future<bool> updateScheduledTask(ScheduledTask task) async {
    try {
      final tasks = await loadScheduledTasks();
      final index = tasks.indexWhere((t) => t.id == task.id);

      if (index == -1) {
        return false;
      }

      tasks[index] = task;
      return await saveScheduledTasks(tasks);
    } catch (e) {
      print('Update timed task failure: $e');
      return false;
    }
  }

  //Delete timed tasks
  static Future<bool> deleteScheduledTask(String taskId) async {
    try {
      final tasks = await loadScheduledTasks();
      tasks.removeWhere((task) => task.id == taskId);
      return await saveScheduledTasks(tasks);
    } catch (e) {
      print('Delete timed task failure: $e');
      return false;
    }
  }

  /// Get timed tasks based on ID
  static Future<ScheduledTask?> getScheduledTaskById(String taskId) async {
    try {
      final tasks = await loadScheduledTasks();
      return tasks.firstWhere(
        (task) => task.id == taskId,
        orElse: () => throw Exception('Task not found'),
      );
    } catch (e) {
      return null;
    }
  }

  /// Get the timed task enabled
  static Future<List<ScheduledTask>> getEnabledScheduledTasks() async {
    final tasks = await loadScheduledTasks();
    return tasks.where((task) => task.isEnabled).toList();
  }

  /// Empty all timed tasks
  static Future<bool> clearScheduledTasks() async {
    try {
      final cleared = await StorageService.remove(_scheduledTasksKey);
      if (cleared) {
        _notifyScheduledTasksChanged(const <ScheduledTask>[]);
      }
      return cleared;
    } catch (e) {
      print('Empty timed task failure: $e');
      return false;
    }
  }

  static void _notifyScheduledTasksChanged(List<ScheduledTask> tasks) {
    _scheduledTasksChangedController.add(
      List<ScheduledTask>.unmodifiable(tasks),
    );
  }
}
