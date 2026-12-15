import 'dart:ui';

import 'package:ui/services/storage_service.dart';

typedef _TextRewriter = String Function(RegExpMatch match);

class LegacyTextLocalizer {
  static Locale? _activeLocale;

  static final Map<String, String> _exactPt = <String, String>{
    'Settings': 'Configurações',
    'Refresh': 'Atualizar',
    'Cancel': 'Cancelar',
    'Delete': 'Excluir',
    'Save': 'Salvar',
    'Confirm': 'Confirmar',
    'Loading': 'Carregando',
    'Loading...': 'Carregando...',
    'Terminal Environment': 'Ambiente de Terminal',
    'Terminal system': 'Sistema do terminal',
    'Choose the Linux system shared by terminal and Agent.': 'Escolha o sistema Linux compartilhado pelo terminal e pelo Agent.',
    'Preparing terminal system…': 'Preparando sistema do terminal…',
    'Canceling download…': 'Cancelando download…',
    'Failed to switch terminal system': 'Falha ao alternar o sistema do terminal',
    'Detection incomplete, please retest to confirm component status.': 'Detecção incompleta. Atualize para confirmar o status dos componentes.',
    'Workspace mounts': 'Montagens do Workspace',
    'Link device directories to the workspace for direct access in terminal and chat. Unmounting does not delete files.': 'Conecte diretórios do dispositivo ao workspace para acesso direto no terminal e no chat. Remover a montagem não exclui os arquivos originais.',
    'Add mount': 'Adicionar montagem',
    'No mounted directories yet.': 'Nenhum diretório montado ainda.',
    'Select a host directory': 'Selecionar diretório do dispositivo',
    'Mount name': 'Nome da montagem',
    'Will appear as `/workspace/<name>`': 'Aparecerá como `/workspace/<nome>`',
    'Mount': 'Montar',
    'Unmount directory': 'Desmontar diretório',
    'Unmount': 'Desmontar',
    'broken': 'inválido',
    'mounted': 'montado',
    'Not confirmed': 'Não confirmado',
    'Running': 'Em execução',
    'Idle': 'Inativo',
    'Repair environment': 'Reparar ambiente',
    'Repairing terminal environment…': 'Reparando ambiente de terminal…',
    'Terminal environment repaired': 'Ambiente de terminal reparado',
    'Failed to repair terminal environment': 'Falha ao reparar o ambiente de terminal',
    'System installation failed': 'Falha na instalação do sistema',
    'Retry': 'Tentar novamente',
    'Dismiss': 'Fechar',
    'Another terminal environment setup task is already running. Please try again later.': 'Outra tarefa de preparação do terminal já está em execução. Tente novamente em instantes.',
    'Another terminal environment is already running. Please try again later.': 'Outro ambiente de terminal já está em execução. Tente novamente em instantes.',
    'Terminal environment setup was canceled. Download progress has been kept.': 'A preparação do ambiente de terminal foi cancelada. O progresso do download foi mantido.',
    'Failed to check the embedded terminal environment.': 'Falha ao verificar o ambiente de terminal integrado.',
    'Preparing embedded terminal environment': 'Iniciando preparação do ambiente de terminal',
    'Starting setup': 'Iniciando configuração',
    'Embedded terminal environment and base Agent CLI packages are ready.': 'O ambiente de terminal integrado e os pacotes base de CLI do Agent estão prontos.',
    'Embedded terminal environment is ready.': 'O ambiente de terminal integrado está pronto.',
    'Embedded terminal environment is ready; base Agent CLI packages are not preinstalled yet.': 'O ambiente de terminal está pronto; os pacotes base de CLI ainda não foram pré-instalados.',
    'Failed to initialize embedded terminal environment.': 'Falha ao inicializar o ambiente de terminal integrado.',
    'Unsupported device ABI. The embedded terminal environment requires arm64-v8a.': 'ABI do dispositivo não suportada. O terminal integrado requer arm64-v8a.',
    'Preparing workspace and runtime directories': 'Preparando diretórios de workspace e execução',
    'Initializing host terminal runtime': 'Inicializando runtime do terminal no dispositivo',
    'Checking terminal runtime resources': 'Verificando recursos do ambiente de terminal',
    'Terminal runtime resources are ready.': 'Recursos do ambiente de terminal prontos.',
    'Failed to install terminal runtime resources.': 'Falha ao instalar os recursos do ambiente de terminal.',
    'Unable to locate terminal rootfs directory.': 'Não foi possível localizar o diretório rootfs do terminal.',
    'Installing offline Alpine runtime resources': 'Instalando recursos offline do Alpine',
    'Extracting offline Alpine runtime resources': 'Extraindo recursos offline do Alpine',
    'Found verified Ubuntu runtime archive.': 'Arquivo verificado do Ubuntu encontrado.',
    'Extracting Ubuntu runtime resources': 'Extraindo recursos do Ubuntu',
    'Preparing official Ubuntu download': 'Preparando download oficial do Ubuntu',
    'Fetching Ubuntu download metadata': 'Obtendo informações de download do Ubuntu',
    'Ubuntu verification failed; restarting full download': 'Falha na verificação do Ubuntu; reiniciando o download completo',
    'Ubuntu runtime verification failed. Check your network and try again.': 'Falha na verificação do Ubuntu. Verifique sua conexão e tente novamente.',
    'Ubuntu download response was empty.': 'A resposta do download do Ubuntu estava vazia.',
    'Ubuntu download exceeded the declared archive size.': 'O download do Ubuntu excedeu o tamanho esperado.',
    'Environment check failed; unable to confirm component status.': 'Falha na verificação do ambiente; não foi possível confirmar o status dos componentes.',
    'Environment setup failed. Please try again later.': 'Falha na configuração do ambiente. Tente novamente mais tarde.',
    'Checking base Agent CLI packages': 'Verificando pacotes base de CLI do Agent',
    'Base Agent CLI packages are ready.': 'Pacotes base de CLI do Agent prontos.',
    'Base Agent CLI package check failed; reinstalling.': 'Falha ao verificar pacotes base de CLI; reinstalando.',
    'Installing base Agent CLI packages (git, python, node, etc.)': 'Instalando pacotes base de CLI (git, python, node, etc.)',
    'Base Agent CLI packages installed.': 'Pacotes base de CLI instalados.',
    'Embedded terminal initialized, but base Agent CLI packages failed verification.': 'Terminal integrado inicializado, mas os pacotes base de CLI falharam na verificação.',
    'Checking selected development tools': 'Verificando ferramentas de desenvolvimento selecionadas',
    'Selected development tools are ready': 'As ferramentas selecionadas estão prontas',
    'Verifying selected development tools': 'Validando ferramentas de desenvolvimento selecionadas',
    'Development environment setup complete': 'Configuração do ambiente de desenvolvimento concluída',
    'All selected components are already installed.': 'Todos os componentes selecionados já estão instalados.',
  };

  static final List<(RegExp, _TextRewriter)> _regexPt =
      <(RegExp, _TextRewriter)>[
        (
          RegExp(r'^Unmount `/workspace/(.+)`\? The original host directory and its files will not be deleted\.$'),
          (match) =>
              'Desmontar `/workspace/${match.group(1)!}`? O diretório original e seus arquivos não serão excluídos.',
        ),
        (
          RegExp(r'^Original directory does not exist or is currently unreadable: (.+)$'),
          (match) =>
              'O diretório original não existe ou não pode ser lido no momento: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Mounted as /workspace/(.+)$'),
          (match) => 'Montado em /workspace/${match.group(1)!}',
        ),
        (
          RegExp(r'^Unmounted /workspace/(.+)$'),
          (match) => 'Desmontado /workspace/${match.group(1)!}',
        ),
        (
          RegExp(r'^Preparing (Ubuntu|Alpine)…$'),
          (match) => 'Preparando ${match.group(1)!}…',
        ),
        (
          RegExp(r'^Terminal system switched to (Ubuntu|Alpine)$'),
          (match) => 'Sistema do terminal alterado para ${match.group(1)!}',
        ),
        (
          RegExp(r'^Preparing (Ubuntu|Alpine) terminal environment$'),
          (match) => 'Preparando ambiente de terminal ${match.group(1)!}',
        ),
        (
          RegExp(r'^Failed to prepare (Ubuntu|Alpine) terminal environment\.$'),
          (match) =>
              'Falha ao preparar o ambiente de terminal ${match.group(1)!}.',
        ),
        (
          RegExp(r'^Verifying (Ubuntu|Alpine) terminal environment$'),
          (match) => 'Verificando ambiente de terminal ${match.group(1)!}',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) terminal environment verification failed: ([\s\S]+)$'),
          (match) =>
              'Falha na verificação do ambiente ${match.group(1)!}: ${match.group(2)!}',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) terminal environment is ready\.$'),
          (match) => 'O ambiente de terminal ${match.group(1)!} está pronto.',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) system is already installed\.$'),
          (match) => 'O sistema ${match.group(1)!} já está instalado.',
        ),
        (
          RegExp(r'^Extracted (Ubuntu|Alpine) rootfs is incomplete\.$'),
          (match) => 'O rootfs extraído do ${match.group(1)!} está incompleto.',
        ),
        (
          RegExp(r'^Downloading Ubuntu runtime (.+) / (.+)$'),
          (match) =>
              'Baixando recursos do Ubuntu ${match.group(1)!} / ${match.group(2)!}',
        ),
        (
          RegExp(r'^Failed to download Ubuntu runtime \(HTTP (\d+)\)\.$'),
          (match) =>
              'Falha ao baixar recursos do Ubuntu (HTTP ${match.group(1)!}).',
        ),
        (
          RegExp(r'^Insufficient storage: Ubuntu setup needs at least (.+), (.+) available\.$'),
          (match) =>
              'Espaço insuficiente: o Ubuntu requer pelo menos ${match.group(1)!}; disponível: ${match.group(2)!}.',
        ),
        (
          RegExp(r'^Environment check failed; unable to confirm component status: ([\s\S]+)$'),
          (match) =>
              'Falha na verificação do ambiente; não foi possível confirmar o status dos componentes: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Environment setup failed: ([\s\S]+)$'),
          (match) => 'Falha na configuração do ambiente: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Missing base Agent CLI packages: (.+)$'),
          (match) => 'Pacotes base de CLI do Agent ausentes: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Installing selected tools: (.+)$'),
          (match) => 'Instalando ferramentas selecionadas: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Environment setup complete: (.+)$'),
          (match) =>
              'Configuração do ambiente concluída: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Embedded terminal initialized, but installing base Agent CLI packages failed: ([\s\S]+)$'),
          (match) =>
              'Terminal integrado inicializado, mas falhou ao instalar pacotes base de CLI: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Embedded terminal initialized, but base Agent CLI packages are still missing: (.+)$'),
          (match) =>
              'Terminal integrado inicializado, mas ainda faltam pacotes base de CLI: ${match.group(1)!}',
        ),
      ];

  static final Map<String, String> _exactAr = <String, String>{
    'Settings': 'الإعدادات',
    'Refresh': 'تحديث',
    'Cancel': 'إلغاء',
    'Delete': 'حذف',
    'Save': 'حفظ',
    'Confirm': 'تأكيد',
    'Loading': 'جارٍ التحميل',
    'Loading...': 'جارٍ التحميل...',
    'Terminal Environment': 'بيئة الطرفية',
    'Terminal system': 'نظام الطرفية',
    'Choose the Linux system shared by terminal and Agent.': 'اختر نظام Linux المشترك بين الطرفية والوكيل.',
    'Preparing terminal system…': 'جارٍ تجهيز نظام الطرفية…',
    'Canceling download…': 'جارٍ إلغاء التنزيل…',
    'Failed to switch terminal system': 'فشل تبديل نظام الطرفية',
    'Detection incomplete, please retest to confirm component status.': 'لم يكتمل الفحص. أعد الفحص لتأكيد حالة المكونات.',
    'Workspace mounts': 'نقاط وصل مساحة العمل',
    'Link device directories to the workspace for direct access in terminal and chat. Unmounting does not delete files.': 'اربط مجلدات الجهاز بمساحة العمل للوصول المباشر في الطرفية والمحادثة. إزالة الوصل لا تحذف الملفات الأصلية.',
    'Add mount': 'إضافة نقطة وصل',
    'No mounted directories yet.': 'لم يتم وصل أي مجلد من الجهاز بعد.',
    'Select a host directory': 'اختيار مجلد الجهاز',
    'Mount name': 'اسم الوصل',
    'Will appear as `/workspace/<name>`': 'سيظهر كـ `/workspace/<الاسم>`',
    'Mount': 'وصل',
    'Unmount directory': 'فصل المجلد',
    'Unmount': 'فصل',
    'broken': 'غير صالح',
    'mounted': 'موصول',
    'Not confirmed': 'غير مؤكد',
    'Running': 'قيد التشغيل',
    'Idle': 'خامل',
    'Repair environment': 'إصلاح البيئة',
    'Repairing terminal environment…': 'جارٍ إصلاح بيئة الطرفية…',
    'Terminal environment repaired': 'تم إصلاح بيئة الطرفية',
    'Failed to repair terminal environment': 'فشل إصلاح بيئة الطرفية',
    'System installation failed': 'فشل تثبيت النظام',
    'Retry': 'إعادة المحاولة',
    'Dismiss': 'إغلاق',
    'Another terminal environment setup task is already running. Please try again later.': 'توجد مهمة أخرى لإعداد الطرفية قيد التشغيل بالفعل. حاول مرة أخرى بعد قليل.',
    'Another terminal environment is already running. Please try again later.': 'توجد بيئة طرفية أخرى قيد التشغيل بالفعل. حاول مرة أخرى بعد قليل.',
    'Terminal environment setup was canceled. Download progress has been kept.': 'تم إلغاء إعداد بيئة الطرفية. تم الاحتفاظ بتقدم التنزيل.',
    'Failed to check the embedded terminal environment.': 'فشل فحص بيئة الطرفية المدمجة.',
    'Preparing embedded terminal environment': 'بدء إعداد بيئة الطرفية المدمجة',
    'Starting setup': 'بدء الإعداد',
    'Embedded terminal environment and base Agent CLI packages are ready.': 'بيئة الطرفية المدمجة وحزم CLI الأساسية للوكيل جاهزة.',
    'Embedded terminal environment is ready.': 'بيئة الطرفية المدمجة جاهزة.',
    'Embedded terminal environment is ready; base Agent CLI packages are not preinstalled yet.': 'بيئة الطرفية المدمجة جاهزة؛ لم يُستكمل التثبيت المسبق لحزم CLI الأساسية بعد.',
    'Failed to initialize embedded terminal environment.': 'فشل تهيئة بيئة الطرفية المدمجة.',
    'Unsupported device ABI. The embedded terminal environment requires arm64-v8a.': 'معمارية الجهاز ABI غير مدعومة. تتطلب الطرفية المدمجة arm64-v8a.',
    'Preparing workspace and runtime directories': 'جارٍ تجهيز مساحة العمل ومجلدات التشغيل',
    'Initializing host terminal runtime': 'جارٍ تهيئة بيئة تشغيل الطرفية على الجهاز',
    'Checking terminal runtime resources': 'جارٍ التحقق من موارد تشغيل بيئة الطرفية',
    'Terminal runtime resources are ready.': 'موارد تشغيل بيئة الطرفية جاهزة.',
    'Failed to install terminal runtime resources.': 'فشل تثبيت موارد تشغيل بيئة الطرفية.',
    'Unable to locate terminal rootfs directory.': 'تعذر تحديد موقع مجلد rootfs للطرفية.',
    'Installing offline Alpine runtime resources': 'جارٍ تثبيت موارد Alpine دون اتصال',
    'Extracting offline Alpine runtime resources': 'جارٍ استخراج موارد Alpine دون اتصال',
    'Found verified Ubuntu runtime archive.': 'تم العثور على ملف تشغيل Ubuntu الصالح.',
    'Extracting Ubuntu runtime resources': 'جارٍ استخراج موارد تشغيل Ubuntu',
    'Preparing official Ubuntu download': 'جارٍ تجهيز التنزيل الرسمي لـ Ubuntu',
    'Fetching Ubuntu download metadata': 'جارٍ جلب معلومات تنزيل Ubuntu',
    'Ubuntu verification failed; restarting full download': 'فشل التحقق من Ubuntu؛ جارٍ إعادة التنزيل الكامل',
    'Ubuntu runtime verification failed. Check your network and try again.': 'فشل التحقق من موارد Ubuntu. تحقق من الشبكة وأعد المحاولة.',
    'Ubuntu download response was empty.': 'استجابة تنزيل Ubuntu فارغة.',
    'Ubuntu download exceeded the declared archive size.': 'تجاوز محتوى تنزيل Ubuntu الحجم المعلن.',
    'Environment check failed; unable to confirm component status.': 'فشل فحص البيئة؛ تعذر تأكيد حالة المكونات.',
    'Environment setup failed. Please try again later.': 'فشل إعداد البيئة. يرجى المحاولة لاحقاً.',
    'Checking base Agent CLI packages': 'جارٍ فحص حزم CLI الأساسية للوكيل',
    'Base Agent CLI packages are ready.': 'حزم CLI الأساسية للوكيل جاهزة.',
    'Base Agent CLI package check failed; reinstalling.': 'حدث خلل أثناء فحص حزم CLI الأساسية؛ جارٍ إعادة التثبيت.',
    'Installing base Agent CLI packages (git, python, node, etc.)': 'جارٍ تثبيت حزم CLI الأساسية (git وpython وnode وغيرها)',
    'Base Agent CLI packages installed.': 'اكتمل تثبيت حزم CLI الأساسية للوكيل.',
    'Embedded terminal initialized, but base Agent CLI packages failed verification.': 'تمت تهيئة الطرفية المدمجة، لكن حزم CLI الأساسية فشلت في التحقق بعد التثبيت.',
    'Checking selected development tools': 'جارٍ فحص أدوات التطوير المحددة',
    'Selected development tools are ready': 'أدوات التطوير المحددة جاهزة',
    'Verifying selected development tools': 'جارٍ التحقق من أدوات التطوير المحددة',
    'Development environment setup complete': 'اكتمل إعداد بيئة التطوير',
    'All selected components are already installed.': 'جميع المكونات المحددة مثبتة بالفعل.',
  };

  static final List<(RegExp, _TextRewriter)> _regexAr =
      <(RegExp, _TextRewriter)>[
        (
          RegExp(r'^Unmount `/workspace/(.+)`\? The original host directory and its files will not be deleted\.$'),
          (match) =>
              'هل تريد فصل `/workspace/${match.group(1)!}`؟ لن يتم حذف المجلد الأصلي ولا الملفات بداخله.',
        ),
        (
          RegExp(r'^Original directory does not exist or is currently unreadable: (.+)$'),
          (match) =>
              'المجلد الأصلي غير موجود أو غير قابل للقراءة حالياً: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Mounted as /workspace/(.+)$'),
          (match) => 'تم الوصل إلى /workspace/${match.group(1)!}',
        ),
        (
          RegExp(r'^Unmounted /workspace/(.+)$'),
          (match) => 'تم فصل /workspace/${match.group(1)!}',
        ),
        (
          RegExp(r'^Preparing (Ubuntu|Alpine)…$'),
          (match) => 'جارٍ تجهيز ${match.group(1)!}…',
        ),
        (
          RegExp(r'^Terminal system switched to (Ubuntu|Alpine)$'),
          (match) => 'تم تبديل نظام الطرفية إلى ${match.group(1)!}',
        ),
        (
          RegExp(r'^Preparing (Ubuntu|Alpine) terminal environment$'),
          (match) => 'جارٍ تجهيز بيئة طرفية ${match.group(1)!}',
        ),
        (
          RegExp(r'^Failed to prepare (Ubuntu|Alpine) terminal environment\.$'),
          (match) => 'فشل تجهيز بيئة طرفية ${match.group(1)!}.',
        ),
        (
          RegExp(r'^Verifying (Ubuntu|Alpine) terminal environment$'),
          (match) => 'جارٍ التحقق من بيئة طرفية ${match.group(1)!}',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) terminal environment verification failed: ([\s\S]+)$'),
          (match) =>
              'فشل التحقق من بيئة ${match.group(1)!}: ${match.group(2)!}',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) terminal environment is ready\.$'),
          (match) => 'بيئة طرفية ${match.group(1)!} جاهزة.',
        ),
        (
          RegExp(r'^(Ubuntu|Alpine) system is already installed\.$'),
          (match) => 'نظام ${match.group(1)!} مثبت بالفعل.',
        ),
        (
          RegExp(r'^Extracted (Ubuntu|Alpine) rootfs is incomplete\.$'),
          (match) => 'مجلد rootfs المستخرج لـ ${match.group(1)!} غير مكتمل.',
        ),
        (
          RegExp(r'^Downloading Ubuntu runtime (.+) / (.+)$'),
          (match) =>
              'جارٍ تنزيل موارد Ubuntu ${match.group(1)!} / ${match.group(2)!}',
        ),
        (
          RegExp(r'^Failed to download Ubuntu runtime \(HTTP (\d+)\)\.$'),
          (match) =>
              'فشل تنزيل موارد Ubuntu (HTTP ${match.group(1)!}).',
        ),
        (
          RegExp(r'^Insufficient storage: Ubuntu setup needs at least (.+), (.+) available\.$'),
          (match) =>
              'المساحة غير كافية: يتطلب Ubuntu ما لا يقل عن ${match.group(1)!}؛ المتاح حالياً: ${match.group(2)!}.',
        ),
        (
          RegExp(r'^Environment check failed; unable to confirm component status: ([\s\S]+)$'),
          (match) =>
              'فشل فحص البيئة؛ تعذر تأكيد حالة المكونات: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Environment setup failed: ([\s\S]+)$'),
          (match) => 'فشل إعداد البيئة: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Missing base Agent CLI packages: (.+)$'),
          (match) => 'تم رصد نقص في حزم CLI الأساسية للوكيل: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Installing selected tools: (.+)$'),
          (match) => 'جارٍ تثبيت أدوات التطوير المحددة: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Environment setup complete: (.+)$'),
          (match) => 'اكتمل إعداد البيئة: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Embedded terminal initialized, but installing base Agent CLI packages failed: ([\s\S]+)$'),
          (match) =>
              'تمت تهيئة الطرفية المدمجة، لكن فشل تثبيت حزم CLI الأساسية: ${match.group(1)!}',
        ),
        (
          RegExp(r'^Embedded terminal initialized, but base Agent CLI packages are still missing: (.+)$'),
          (match) =>
              'تمت تهيئة الطرفية المدمجة، لكن حزم CLI الأساسية لا تزال مفقودة: ${match.group(1)!}',
        ),
      ];

  static void setResolvedLocale(Locale locale) {
    _activeLocale = locale;
  }

  static void clearResolvedLocale() {
    _activeLocale = null;
  }

  static Locale get _resolvedLocale {
    final activeLocale = _activeLocale;
    if (activeLocale != null) {
      return activeLocale;
    }
    try {
      return StorageService.getResolvedLocale();
    } catch (_) {
      return const Locale('en');
    }
  }

  static bool get isEnglish => _resolvedLocale.languageCode == 'en';

  static String localize(String text, {Locale? locale}) {
    final targetLocale = locale ?? _resolvedLocale;
    final lang = targetLocale.languageCode.toLowerCase();
    if (lang == 'pt') {
      final exact = _exactPt[text];
      if (exact != null) return exact;
      for (final (pattern, rewrite) in _regexPt) {
        final match = pattern.firstMatch(text);
        if (match != null) return rewrite(match);
      }
    } else if (lang == 'ar') {
      final exact = _exactAr[text];
      if (exact != null) return exact;
      for (final (pattern, rewrite) in _regexAr) {
        final match = pattern.firstMatch(text);
        if (match != null) return rewrite(match);
      }
    }
    return text;
  }
}
