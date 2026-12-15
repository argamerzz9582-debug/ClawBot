const String kAccessibilityPermissionId = 'accessibility';
const String kOverlayPermissionId = 'overlay';
const String kInstalledAppsPermissionId = 'installed_apps';
const String kShizukuPermissionId = 'shizuku';
const String kWorkspaceStoragePermissionId = 'workspace_storage';
const String kPublicStoragePermissionId = 'public_storage';

const List<String> kTaskExecutionRequiredPermissionIds = <String>[
  kAccessibilityPermissionId,
  kOverlayPermissionId,
];

const Set<String> _executionPermissionIds = <String>{
  kAccessibilityPermissionId,
  kOverlayPermissionId,
  kInstalledAppsPermissionId,
  kShizukuPermissionId,
  kWorkspaceStoragePermissionId,
  kPublicStoragePermissionId,
};

const Map<String, String> _executionPermissionAliases = <String, String>{
  '\u{65e0}\u{969c}\u{788d}\u{6743}\u{9650}': kAccessibilityPermissionId,
  'Android GUI \u{65e0}\u{969c}\u{788d}\u{6743}\u{9650}': kAccessibilityPermissionId,
  'Accessibility': kAccessibilityPermissionId,
  'Accessibility Permission': kAccessibilityPermissionId,
  '\u{60ac}\u{6d6e}\u{7a97}\u{6743}\u{9650}': kOverlayPermissionId,
  'Overlay': kOverlayPermissionId,
  'Overlay Permission': kOverlayPermissionId,
  '\u{5e94}\u{7528}\u{5217}\u{8868}\u{8bfb}\u{53d6}\u{6743}\u{9650}': kInstalledAppsPermissionId,
  'Installed Apps Access': kInstalledAppsPermissionId,
  'Installed Apps Permission': kInstalledAppsPermissionId,
  'Shizuku \u{6743}\u{9650}': kShizukuPermissionId,
  'Shizuku Permission': kShizukuPermissionId,
  '\u{5185}\u{7f6e} workspace': kWorkspaceStoragePermissionId,
  'Built-in workspace': kWorkspaceStoragePermissionId,
  '\u{516c}\u{5171}\u{6587}\u{4ef6}\u{8bbf}\u{95ee}': kPublicStoragePermissionId,
  'Public Storage Access': kPublicStoragePermissionId,
};

List<String> normalizeRequiredPermissionIds(Iterable<dynamic>? rawIds) {
  if (rawIds == null) return const <String>[];
  return rawIds
      .map((item) => item.toString().trim())
      .where((item) => item.isNotEmpty)
      .toSet()
      .toList(growable: false);
}

List<String> resolveExecutionPermissionIds(Iterable<dynamic>? rawValues) {
  if (rawValues == null) return const <String>[];
  return rawValues
      .map((item) => item.toString().trim())
      .map((item) => _executionPermissionAliases[item] ?? item)
      .where(_executionPermissionIds.contains)
      .toSet()
      .toList(growable: false);
}

class AuthorizePageArgs {
  final List<String> requiredPermissionIds;

  const AuthorizePageArgs({this.requiredPermissionIds = const <String>[]});

  static const AuthorizePageArgs taskExecution = AuthorizePageArgs(
    requiredPermissionIds: kTaskExecutionRequiredPermissionIds,
  );
}
