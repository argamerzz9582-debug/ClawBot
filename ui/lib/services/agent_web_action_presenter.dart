import 'package:ui/core/router/go_router_manager.dart';
import 'package:ui/services/agent_web_status_service.dart';
import 'package:ui/services/clawbot_plugin_service.dart';
import 'package:ui/utils/ui.dart';

/// Presents the user-facing result of an Agent Web plugin action.
///
/// Both the Agent settings page and global quick launch surfaces use this
/// presenter so runtime outcomes never drift into page-specific behavior.
class AgentWebActionPresenter {
  const AgentWebActionPresenter._();

  static Future<void> invoke(ClawBotPluginActionItem action) async {
    final label = action.localizedPresentationValue(
      'label',
      fallback: action.displayName,
    );

    try {
      final response = await ClawBotPluginService.invokeAction(
        action.pluginId,
        action.id,
      );
      final code = response['code']?.toString().trim() ?? '';
      switch (code) {
        case 'OPENED':
          showToast('$label opened');
          return;
        case 'RUNTIME_MISSING':
          final responsePackageId =
              response['packageId']?.toString().trim() ?? '';
          final packageId = responsePackageId.isNotEmpty
              ? responsePackageId
              : action.presentation['packageId']?.toString().trim() ?? '';
          GoRouterManager.push(
            packageId.isEmpty
                ? '/home/termux_setting'
                : '/home/termux_setting?focus=${Uri.encodeComponent(packageId)}',
          );
          return;
        case 'PROVIDER_REQUIRED':
          showToast(
            'Configure the shared Dispatch Provider first',
            type: ToastType.warning,
          );
          GoRouterManager.push('/home/model_provider_setting');
          return;
        case 'MODEL_REQUIRED':
          showToast(
            'Select a model for Dispatch first',
            type: ToastType.warning,
          );
          GoRouterManager.push('/home/model_provider_setting');
          return;
        case 'UNSUPPORTED_PROVIDER':
          showToast(
            '$label does not support the current Provider protocol',
            type: ToastType.warning,
          );
          return;
        case 'URL_TIMEOUT':
          showToast(
            '$label timed out and was stopped',
            type: ToastType.error,
          );
          return;
        case 'STOP_FAILED':
          showToast(
            'The previous $label process could not be stopped; check Terminal settings and retry',
            type: ToastType.error,
          );
          return;
        case 'BROWSER_UNAVAILABLE':
          showToast(
            'No system browser is available',
            type: ToastType.error,
          );
          return;
        case 'PAIRING_FAILED':
          showToast(
            'Could not create a sign-in link for $label. Try opening it again.',
            type: ToastType.error,
          );
          return;
        default:
          showToast(
            'Failed to start $label',
            type: ToastType.error,
          );
      }
    } catch (error) {
      showToast(
        'Failed to open Web UI: $error',
        type: ToastType.error,
      );
    }
  }

  /// Stops the managed Web process behind [action] and presents the outcome.
  /// Returns true when the runtime confirms the process stopped.
  static Future<bool> stop(ClawBotPluginActionItem action) async {
    final label = action.localizedPresentationValue(
      'label',
      fallback: action.displayName,
    );

    try {
      final stopped = await AgentWebStatusService.stop(action);
      if (stopped) {
        showToast('$label stopped');
        return true;
      }
      showToast(
        'Failed to stop $label; try again',
        type: ToastType.error,
      );
      return false;
    } catch (error) {
      showToast(
        'Failed to stop Web UI: $error',
        type: ToastType.error,
      );
      return false;
    }
  }
}
