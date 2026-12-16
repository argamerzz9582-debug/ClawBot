import 'package:go_router/go_router.dart';
import 'pages/execution_history/clawbot_flow_execution_center_page.dart';
import 'pages/execution_history/run_log_detail_page.dart';
import 'pages/scheduled_tasks/scheduled_task_list_page.dart';
import 'pages/usage_statistics/usage_statistics_page.dart';

/// Task module routing configuration
List<GoRoute> taskRoutes = [
  GoRoute(
    path: '/task/execution_history',
    name: 'task/execution_history',
    builder: (context, state) => const UsageStatisticsPage(),
  ),

  // Timed Tasks List Page
  GoRoute(
    path: '/task/scheduled_tasks',
    name: 'task/scheduled_tasks',
    builder: (context, state) =>
        ScheduledTaskListPage(initialTab: state.uri.queryParameters['tab']),
  ),
  GoRoute(
    path: '/task/clawbot_flow',
    name: 'task/clawbot_flow',
    builder: (context, state) => ClawBotFlowExecutionCenterPage(
      initialTab: state.uri.queryParameters['tab'],
      initialFunctionId: state.uri.queryParameters['functionId'],
    ),
  ),
  GoRoute(
    path: '/task/run_logs',
    name: 'task/run_logs',
    redirect: (context, state) => '/task/clawbot_flow?tab=run_logs',
  ),
  GoRoute(
    path: '/task/run_log/:runId',
    name: 'task/run_log',
    builder: (context, state) =>
        RunLogDetailPage(runId: state.pathParameters['runId']!),
  ),
];
