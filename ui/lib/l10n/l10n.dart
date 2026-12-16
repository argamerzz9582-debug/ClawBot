import 'package:flutter/material.dart';
import 'package:ui/l10n/generated/app_localizations.dart';
import 'package:ui/l10n/generated/app_localizations_en.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';

extension AppL10nBuildContextX on BuildContext {
  AppLocalizations get l10n =>
      AppLocalizations.of(this) ?? AppLocalizationsEn();

  String trLegacy(String text) {
    final resolvedLocale = AppLocalizations.of(this) == null
        ? const Locale('en')
        : Localizations.localeOf(this);
    return LegacyTextLocalizer.localize(text, locale: resolvedLocale);
  }
}
