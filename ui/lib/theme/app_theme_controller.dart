import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_riverpod/legacy.dart';
import 'package:ui/services/storage_service.dart';
import 'package:ui/theme/app_theme_mode.dart';

final appThemeModeProvider =
    StateNotifierProvider<AppThemeController, AppThemeMode>(
      (ref) => AppThemeController(),
    );

class AppThemeController extends StateNotifier<AppThemeMode> {
  AppThemeController() : super(StorageService.getThemeMode());

  Future<void> setThemeMode(AppThemeMode mode) async {
    if (state == mode) {
      return;
    }
    // Update only Flutter end state (smooth transition by MaterialApp.themeAnimationDuration)+
    // Persistent storage (for the next cold start App.onCreate -> applyStoredApplicationNightMode
    // Read the new value with StartupThemeResolver.resolveSplashTheme).
    // Run-time does not call native applyThemeMode:UiModeManager.setApplicationNightMode /
    // AppCompatDelegate.setDefaultNightMode It triggers the activity reconstruction, FlutterView.
    // During the reconstruction, windowBackground grab the screen, which is the root cause of the black flash of the whole screen.
    state = mode;
    await StorageService.setThemeMode(mode);
  }
}
