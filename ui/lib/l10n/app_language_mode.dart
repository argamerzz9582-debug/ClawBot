import 'dart:ui';

enum AppLanguageMode {
  system('system'),
  en('en'),
  ptBr('ptBr'),
  ar('ar');

  const AppLanguageMode(this.storageValue);

  final String storageValue;

  static AppLanguageMode fromStorageValue(String? raw) {
    final normalized = raw?.trim();
    // Releases with a Simplified Chinese option stored `zhHans`. English is
    // now canonical, so upgrade that preference explicitly instead of
    // silently returning an unsupported locale.
    if (normalized == 'zhHans' || normalized == 'zh' || normalized == 'zh-CN') {
      return AppLanguageMode.en;
    }
    return AppLanguageMode.values.firstWhere(
      (mode) => mode.storageValue == normalized,
      orElse: () => AppLanguageMode.system,
    );
  }
}

class ResolvedAppLocale {
  const ResolvedAppLocale({
    required this.mode,
    required this.systemLocale,
    required this.locale,
  });

  final AppLanguageMode mode;
  final Locale systemLocale;
  final Locale locale;

  bool get isEnglish => locale.languageCode == 'en';
  bool get isPortuguese => locale.languageCode == 'pt';
  bool get isArabic => locale.languageCode == 'ar';
  String get brandName => 'ClawBot';
}

ResolvedAppLocale resolveAppLocale({
  required AppLanguageMode mode,
  required Locale systemLocale,
}) {
  final normalizedSystemLocale = _normalizeSupportedLocale(systemLocale);
  final resolvedLocale = switch (mode) {
    AppLanguageMode.system => normalizedSystemLocale,
    AppLanguageMode.en => const Locale('en', 'US'),
    AppLanguageMode.ptBr => const Locale('pt', 'BR'),
    AppLanguageMode.ar => const Locale('ar'),
  };

  return ResolvedAppLocale(
    mode: mode,
    systemLocale: normalizedSystemLocale,
    locale: resolvedLocale,
  );
}

Locale _normalizeSupportedLocale(Locale locale) {
  return switch (locale.languageCode.toLowerCase()) {
    'pt' => const Locale('pt', 'BR'),
    'ar' => const Locale('ar'),
    // Chinese and every other unsupported system language use English UI;
    // user/model content still retains CJK font fallback.
    _ => const Locale('en', 'US'),
  };
}
