import 'package:flutter/material.dart';
import 'package:ui/core/router/go_router_manager.dart';
import 'package:ui/features/home/pages/clawbot_workspace/widgets/clawbot_workspace_browser.dart';
import 'package:ui/services/app_background_service.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/widgets/app_background_widgets.dart';
import 'package:ui/widgets/common_app_bar.dart';
import 'package:ui/widgets/clawbot_adaptive_layout.dart';
import 'package:ui/widgets/clawbot_header_body.dart';

class ClawBotWorkspacePage extends StatefulWidget {
  final String workspacePath;
  final String? workspaceId;
  final String? workspaceShellPath;

  const ClawBotWorkspacePage({
    super.key,
    required this.workspacePath,
    this.workspaceId,
    this.workspaceShellPath,
  });

  @override
  State<ClawBotWorkspacePage> createState() => _ClawBotWorkspacePageState();
}

class _ClawBotWorkspacePageState extends State<ClawBotWorkspacePage> {
  final GlobalKey<ClawBotWorkspaceBrowserState> _browserKey =
      GlobalKey<ClawBotWorkspaceBrowserState>();
  bool _browserCanGoUp = false;

  void _handleBackPressed() {
    final browserState = _browserKey.currentState;
    if (browserState != null && browserState.canGoUp) {
      browserState.openParentDirectory();
    } else {
      GoRouterManager.pop();
    }
  }

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<AppBackgroundConfig>(
      valueListenable: AppBackgroundService.notifier,
      builder: (context, backgroundConfig, _) {
        final palette = context.clawbotPalette;
        final backgroundActive = backgroundConfig.isActive;
        return PopScope(
          canPop: !_browserCanGoUp,
          onPopInvokedWithResult: (didPop, _) {
            if (didPop) return;
            _handleBackPressed();
          },
          child: Scaffold(
            backgroundColor: Colors.transparent,
            body: Stack(
              fit: StackFit.expand,
              children: [
                Positioned.fill(
                  child: AppBackgroundLayer(
                    config: backgroundConfig,
                    fallbackColor: palette.previewFallback,
                    layerKey: const ValueKey('workspace-page-background'),
                  ),
                ),
                SafeArea(
                  child: ClawBotHeaderBody(
                    header: CommonAppBar(
                      title: 'Workspace',
                      primary: false,
                      backgroundColor: backgroundSurfaceColor(
                        translucent: backgroundActive,
                        baseColor: palette.surfacePrimary,
                        opacity: 0.68,
                      ),
                      onBackPressed: _handleBackPressed,
                    ),
                    body: ClawBotContentWidth(
                      key: const ValueKey('workspace-browser-column'),
                      child: ClawBotWorkspaceBrowser(
                        key: _browserKey,
                        workspacePath: widget.workspacePath,
                        workspaceShellPath: widget.workspaceShellPath,
                        enableSystemBackHandler: false,
                        translucentSurfaces: backgroundActive,
                        showBreadcrumbHeader: true,
                        showHeaderTitle: false,
                        onCanGoUpChanged: (canGoUp) {
                          if (_browserCanGoUp == canGoUp || !mounted) {
                            return;
                          }
                          setState(() {
                            _browserCanGoUp = canGoUp;
                          });
                        },
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}
