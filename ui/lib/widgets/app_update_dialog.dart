import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher_string.dart';
import 'package:ui/services/app_update_service.dart';
import 'package:ui/services/special_permission.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/utils/ui.dart';

Future<void> showAppUpdateDialog(
  BuildContext context,
  AppUpdateStatus status,
) async {
  final hasDirectInstall = status.canInstall;
  final palette = context.clawbotPalette;
  final confirmed = await AppDialog.confirm(
    context,
    title: 'New version available',
    cancelText: 'Later',
    confirmText: hasDirectInstall
        ? 'Update now'
        : 'Go to Release',
    confirmButtonColor: context.isDarkTheme
        ? Color.lerp(palette.accentPrimary, palette.pageBackground, 0.42)!
        : palette.accentPrimary,
    content: _AppUpdateDialogContent(status: status),
    fitsContent: true,
    barrierDismissible: true,
  );

  if (confirmed != true || !context.mounted) {
    return;
  }

  if (!hasDirectInstall) {
    if (status.releaseUrl.isEmpty) {
      showToast(
        'No available Release URL',
        type: ToastType.error,
      );
      return;
    }
    final launched = await launchUrlString(
      status.releaseUrl,
      mode: LaunchMode.externalApplication,
    );
    if (!launched) {
      showToast(
        'Failed to open Release page',
        type: ToastType.error,
      );
    }
    return;
  }

  try {
    final notificationGranted = await ensureNotificationPermission();
    if (!notificationGranted) {
      showToast(
        'Notification permission is not granted. Download will continue, but system download progress will not be shown.',
        type: ToastType.warning,
      );
    }
    final result = await AppUpdateService.installLatestApk();
    final toastType = result.success ? ToastType.success : ToastType.warning;
    final message = result.message.isEmpty
        ? 'Update installation failed'
        : result.message;
    showToast(message, type: toastType);
  } catch (_) {
    showToast(
      'Failed to start update',
      type: ToastType.error,
    );
  }
}

class _AppUpdateDialogContent extends StatelessWidget {
  final AppUpdateStatus status;

  const _AppUpdateDialogContent({required this.status});

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final isDark = context.isDarkTheme;
    final notesSurfaceColor = isDark
        ? palette.surfaceSecondary.withValues(alpha: 0.82)
        : const Color(0xFFF6F8FA);
    final notesBorderColor = isDark
        ? palette.borderSubtle.withValues(alpha: 0.72)
        : const Color(0xFFE6EDF5);
    final publishedAt = status.publishedAt > 0
        ? DateTime.fromMillisecondsSinceEpoch(status.publishedAt)
        : null;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _InfoRow(
          label: 'Current version',
          value: status.currentVersionLabel,
        ),
        const SizedBox(height: 8),
        _InfoRow(
          label: 'Latest version',
          value: status.latestVersionLabel,
        ),
        if (publishedAt != null) ...[
          const SizedBox(height: 8),
          _InfoRow(
            label: 'Published at',
            value:
                '${publishedAt.year.toString().padLeft(4, '0')}-${publishedAt.month.toString().padLeft(2, '0')}-${publishedAt.day.toString().padLeft(2, '0')}',
          ),
        ],
        if (status.releaseNotes.isNotEmpty) ...[
          const SizedBox(height: 12),
          Text(
            'Release notes',
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w600,
              color: palette.textPrimary,
            ),
          ),
          const SizedBox(height: 6),
          Container(
            constraints: const BoxConstraints(maxHeight: 140),
            width: double.infinity,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: notesSurfaceColor,
              borderRadius: BorderRadius.circular(12),
              border: Border.all(color: notesBorderColor),
            ),
            child: SingleChildScrollView(
              child: Text(
                status.releaseNotes,
                style: TextStyle(
                  fontSize: 12,
                  height: 1.6,
                  color: palette.textSecondary,
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}

class _InfoRow extends StatelessWidget {
  final String label;
  final String value;

  const _InfoRow({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    final palette = context.clawbotPalette;
    final labelColor = context.isDarkTheme
        ? palette.textTertiary
        : const Color(0xFF5F6F89);
    return Row(
      children: [
        SizedBox(
          width: 68,
          child: Text(
            label,
            style: TextStyle(
              fontSize: 12,
              color: labelColor,
              fontWeight: FontWeight.w500,
            ),
          ),
        ),
        Expanded(
          child: Text(
            value,
            style: TextStyle(
              fontSize: 13,
              color: palette.textPrimary,
              fontWeight: FontWeight.w600,
            ),
          ),
        ),
      ],
    );
  }
}
