import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/l10n/app_language_mode.dart';
import 'package:ui/l10n/legacy_text_localizer.dart';

void main() {
  tearDown(LegacyTextLocalizer.clearResolvedLocale);

  test('uses English canonical strings and maps legacy Chinese preferences', () {
    expect(AppLanguageMode.fromStorageValue('zhHans'), AppLanguageMode.en);
    final resolved = resolveAppLocale(
      mode: AppLanguageMode.system,
      systemLocale: const Locale('zh', 'CN'),
    );
    expect(resolved.locale, const Locale('en', 'US'));
    expect(resolved.isEnglish, isTrue);

    LegacyTextLocalizer.setResolvedLocale(const Locale('zh'));
    expect(LegacyTextLocalizer.localize('Settings'), 'Settings');

    LegacyTextLocalizer.setResolvedLocale(const Locale('en'));
    expect(
      LegacyTextLocalizer.localize(
        'Another terminal environment setup task is already running. Please try again later.',
      ),
      'Another terminal environment setup task is already running. Please try again later.',
    );
  });

  test('supports pt-BR locale resolution, exact text, and dynamic messages', () {
    final autoPt = resolveAppLocale(
      mode: AppLanguageMode.system,
      systemLocale: const Locale('pt', 'BR'),
    );
    expect(autoPt.locale, const Locale('pt', 'BR'));
    expect(autoPt.isPortuguese, isTrue);
    expect(autoPt.brandName, 'ClawBot');

    expect(
      LegacyTextLocalizer.localize(
        'Another terminal environment setup task is already running. Please try again later.',
        locale: const Locale('pt', 'BR'),
      ),
      'Outra tarefa de preparação do terminal já está em execução. Tente novamente em instantes.',
    );
    expect(
      LegacyTextLocalizer.localize(
        'Another terminal environment is already running. Please try again later.',
        locale: const Locale('pt', 'BR'),
      ),
      'Outro ambiente de terminal já está em execução. Tente novamente em instantes.',
    );
    expect(
      LegacyTextLocalizer.localize(
        'Embedded terminal initialized, but installing base Agent CLI packages failed: 403 Forbidden',
        locale: const Locale('pt', 'BR'),
      ),
      'Terminal integrado inicializado, mas falhou ao instalar pacotes base de CLI: 403 Forbidden',
    );
    expect(
      LegacyTextLocalizer.localize('Settings', locale: const Locale('pt', 'BR')),
      'Configurações',
    );
  });

  test('supports ar locale resolution, exact text, and dynamic messages', () {
    final autoAr = resolveAppLocale(
      mode: AppLanguageMode.system,
      systemLocale: const Locale('ar', 'SA'),
    );
    expect(autoAr.locale, const Locale('ar'));
    expect(autoAr.isArabic, isTrue);
    expect(autoAr.brandName, 'ClawBot');

    final explicitAr = resolveAppLocale(
      mode: AppLanguageMode.ar,
      systemLocale: const Locale('zh', 'CN'),
    );
    expect(explicitAr.locale, const Locale('ar'));
    expect(
      LegacyTextLocalizer.localize(
        'Another terminal environment setup task is already running. Please try again later.',
        locale: const Locale('ar'),
      ),
      'توجد مهمة أخرى لإعداد الطرفية قيد التشغيل بالفعل. حاول مرة أخرى بعد قليل.',
    );
    expect(
      LegacyTextLocalizer.localize(
        'Another terminal environment is already running. Please try again later.',
        locale: const Locale('ar'),
      ),
      'توجد بيئة طرفية أخرى قيد التشغيل بالفعل. حاول مرة أخرى بعد قليل.',
    );
    expect(
      LegacyTextLocalizer.localize(
        'Embedded terminal initialized, but installing base Agent CLI packages failed: 403 Forbidden',
        locale: const Locale('ar'),
      ),
      'تمت تهيئة الطرفية المدمجة، لكن فشل تثبيت حزم CLI الأساسية: 403 Forbidden',
    );
  });
}
