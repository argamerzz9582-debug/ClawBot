import 'package:flutter/material.dart';
import 'package:ui/features/home/pages/authorize/accessibility_permission_prompt.dart';
import 'package:ui/features/home/pages/authorize/authorize_page_args.dart';
import 'package:ui/features/home/pages/authorize/widgets/permission_section.dart';
import 'package:ui/services/device_service.dart';
import 'package:ui/services/permission_registry.dart';
import 'package:ui/services/special_permission.dart';

/// Rights Management Services
//Provides a unified permission checking, state management, and conversion method
class PermissionService {
  PermissionService._();

  static _PermissionDisplaySpec? _specialDisplaySpec(String id) {
    return switch (id) {
      kAccessibilityPermissionId => _PermissionDisplaySpec(
        id: kAccessibilityPermissionId,
        iconPath: 'assets/welcome/permission_overlay.svg',
        iconWidth: 32,
        iconHeight: 32,
        name: 'Accessibility Permission',
        description: 'Observe the screen and perform taps, swipes, and text input',
      ),
      kWorkspaceStoragePermissionId => _PermissionDisplaySpec(
        id: kWorkspaceStoragePermissionId,
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32,
        iconHeight: 32,
        name: 'Built-in workspace',
        description: 'ClawBot maintains `/workspace` internally; public storage permission is usually unnecessary',
      ),
      kPublicStoragePermissionId => _PermissionDisplaySpec(
        id: kPublicStoragePermissionId,
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32,
        iconHeight: 32,
        name: 'Public Storage Access',
        description: 'Allow agent to read/write files in public storage',
      ),
      kShizukuPermissionId => _PermissionDisplaySpec(
        id: kShizukuPermissionId,
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32,
        iconHeight: 32,
        name: 'Shizuku Permission',
        description: 'Optional advanced system actions for the agent',
      ),
      _ => null,
    };
  }

  /// List of brand loading permissions by brand
  static List<PermissionSpec> loadSpecs({
    required String brand,
    bool includeOptionalAdvanced = false,
  }) {
    return PermissionRegistry.getPermissions(
      brand: brand,
      includeOptionalAdvanced: includeOptionalAdvanced,
    );
  }

  //Convert permission specifications to PermissionData (for use by UI components)
  ///
  /// [specs] List of permission specifications
  /// [context] BuildContext, used to display custom authorization pop-ups
  static List<PermissionData> specsToPermissionData(
    List<PermissionSpec> specs, {
    required BuildContext context,
  }) {
    return specs.map((spec) {
      return PermissionData(
        id: spec.id,
        iconPath: spec.iconPath,
        iconWidth: spec.iconWidth,
        iconHeight: spec.iconHeight,
        name: spec.name,
        description: spec.description,
        onAuthorize: () async {
          // Prioritize the custom authorization method defined in spec
          if (spec.customAuthMethod != null) {
            await spec.customAuthMethod!(context);
          } else {
            // Using the default native method
            await spePermission.invokeMethod(spec.openMethod);
          }
        },
        checkAuthorization: () async {
          // Prioritize custom check methods defined in spec
          if (spec.customCheckMethod != null) {
            return await spec.customCheckMethod!();
          }

          // Check with the default native method
          try {
            if (spec.checkMethod.isEmpty) {
              return false;
            }
            final result = await spePermission.invokeMethod(spec.checkMethod);
            return result ?? false;
          } catch (e) {
            print('Check permissions ${spec.id} Failure: $e');
            return false;
          }
        },
        iconInfo: spec.infoLabel,
        iconClick: spec.onInfoClick,
      );
    }).toList();
  }

  /// Check for missing permissions in the list of specified permissions
  ///
  /// [specs] List of permission specifications
  /// Returns a list of unauthorized permission specifications
  static Future<List<PermissionSpec>> getMissing(
    List<PermissionSpec> specs,
  ) async {
    final missing = <PermissionSpec>[];

    for (final spec in specs) {
      try {
        // Prioritize the use of custom inspection methods
        if (spec.customCheckMethod != null) {
          final granted = await spec.customCheckMethod!();
          print('Permission ${spec.id} Authorization status (custom check): $granted');
          if (!granted) {
            missing.add(spec);
          }
          continue;
        }

        final granted = await spePermission.invokeMethod(spec.checkMethod);
        print('Permission ${spec.id} Authorization status: $granted');
        if (granted != true) {
          missing.add(spec);
        }
      } catch (e) {
        print('Check permissions ${spec.id} Failure: $e');
        missing.add(spec);
      }
    }

    return missing;
  }

  /// Check if all permissions are authorized
  static Future<bool> allGranted(List<PermissionSpec> specs) async {
    final missing = await getMissing(specs);
    return missing.isEmpty;
  }

  /// Check the list of specified permission specifications
  ///
  //Check the authorization status for each PermissionData and update its notifier
  /// [permissions] list of permission data to be checked
  static Future<void> checkPermissions(List<PermissionData> permissions) async {
    for (var item in permissions) {
      bool granted = await item.checkAuthorization();
      item.notifier.value = granted;
    }
  }

  //Check if all permissions are authorized
  ///
  /// [permissions] Permissions data list
  /// Return whether all authorizations are
  static bool checkAllAuthorized(List<PermissionData> permissions) {
    return permissions.every((item) => item.notifier.value);
  }

  static bool checkAuthorizedByIds(
    List<PermissionData> permissions,
    Set<String> requiredIds,
  ) {
    if (requiredIds.isEmpty) {
      return checkAllAuthorized(permissions);
    }

    final matchedPermissions = permissions
        .where((item) => requiredIds.contains(item.id))
        .toList(growable: false);
    final matchedIds = matchedPermissions.map((item) => item.id).toSet();

    if (!requiredIds.every(matchedIds.contains)) {
      return false;
    }

    return matchedPermissions.every((item) => item.notifier.value);
  }

  //Check for missing permissions at the specified level
  ///
  /// [brand] Equipment Brand
  /// [level] permission level
  /// Returns a list of unauthorized permissions specifications under this level
  static Future<List<PermissionSpec>> getMissingByLevel({
    required String brand,
    required PermissionLevel level,
    bool includeOptionalAdvanced = false,
  }) async {
    final specs = PermissionRegistry.getPermissionsByLevel(
      brand: brand,
      level: level,
      includeOptionalAdvanced: includeOptionalAdvanced,
    );
    return getMissing(specs);
  }

  /// Check whether the specified level permissions are all authorized
  ///
  /// [brand] Equipment Brand
  /// [level] permission level
  /// Return whether all authorizations are
  static Future<bool> allGrantedByLevel({
    required String brand,
    required PermissionLevel level,
    bool includeOptionalAdvanced = false,
  }) async {
    final missing = await getMissingByLevel(
      brand: brand,
      level: level,
      includeOptionalAdvanced: includeOptionalAdvanced,
    );
    return missing.isEmpty;
  }

  static PermissionData? buildSpecialPermissionData(
    String id, {
    required BuildContext context,
  }) {
    final spec = _specialDisplaySpec(id);
    if (spec == null) {
      return null;
    }
    switch (id) {
      case kAccessibilityPermissionId:
        return _buildDisplayPermissionData(
          spec,
          onAuthorize: () async {
            await showAccessibilityPermissionPrompt(context);
          },
          checkAuthorization: () async {
            try {
              return await spePermission.invokeMethod<bool>(
                    'isAndroidGuiAccessibilityReady',
                  ) ??
                  false;
            } catch (_) {
              return false;
            }
          },
        );
      case kWorkspaceStoragePermissionId:
        return _buildDisplayPermissionData(
          spec,
          onAuthorize: openWorkspaceStorageSettings,
          checkAuthorization: isWorkspaceStorageAccessGranted,
        );
      case kPublicStoragePermissionId:
        return _buildDisplayPermissionData(
          spec,
          onAuthorize: openPublicStorageSettings,
          checkAuthorization: isPublicStorageAccessGranted,
        );
      case kShizukuPermissionId:
        return _buildDisplayPermissionData(
          spec,
          onAuthorize: () async {
            await ensureShizukuPermission(context);
          },
          checkAuthorization: () async {
            final status = await getShizukuStatus();
            return status.isGranted;
          },
        );
    }
    return null;
  }

  static List<PermissionData> buildDisplayPermissionsForIds(
    Iterable<String> ids,
  ) {
    return ids
        .map((id) {
          final special = _specialDisplaySpec(id);
          if (special != null) {
            return _buildDisplayPermissionData(
              special,
              onAuthorize: () async {},
              checkAuthorization: () async => false,
            );
          }
          return switch (id) {
            kOverlayPermissionId => PermissionData(
              id: kOverlayPermissionId,
              iconPath: 'assets/welcome/permission_overlay.svg',
              iconWidth: 32,
              iconHeight: 32,
              name: 'Overlay Permission',
              description: 'Desktop overlay for quick access',
              onAuthorize: () async {},
              checkAuthorization: () async => false,
            ),
            kInstalledAppsPermissionId => PermissionData(
              id: kInstalledAppsPermissionId,
              iconPath: 'assets/welcome/permission_installed_apps.svg',
              iconWidth: 32,
              iconHeight: 32,
              name: 'Installed Apps Access',
              description: 'Identify installed apps for app context',
              onAuthorize: () async {},
              checkAuthorization: () async => false,
            ),
            kShizukuPermissionId => PermissionData(
              id: kShizukuPermissionId,
              iconPath: 'assets/welcome/permission_installed_apps.svg',
              iconWidth: 32,
              iconHeight: 32,
              name: 'Shizuku Permission',
              description: 'Optional advanced system actions for the agent',
              onAuthorize: () async {},
              checkAuthorization: () async => false,
            ),
            _ => null,
          };
        })
        .whereType<PermissionData>()
        .toList(growable: false);
  }

  static PermissionData _buildDisplayPermissionData(
    _PermissionDisplaySpec spec, {
    required Future<void> Function() onAuthorize,
    required Future<bool> Function() checkAuthorization,
  }) {
    return PermissionData(
      id: spec.id,
      iconPath: spec.iconPath,
      iconWidth: spec.iconWidth,
      iconHeight: spec.iconHeight,
      name: spec.name,
      description: spec.description,
      onAuthorize: onAuthorize,
      checkAuthorization: checkAuthorization,
    );
  }
}

class _PermissionDisplaySpec {
  final String id;
  final String iconPath;
  final double iconWidth;
  final double iconHeight;
  final String name;
  final String description;

  const _PermissionDisplaySpec({
    required this.id,
    required this.iconPath,
    required this.iconWidth,
    required this.iconHeight,
    required this.name,
    required this.description,
  });
}

/// Quickly check the number of missing permissions to assist functions
///
/// [brand] Device brands such as 'huawei', 'xiaomi', 'oppo', 'vivo', etc.
/// If the brand is null or empty string, the device brand is automatically detected
Future<int> checkMissingPermissions(String? brand) async {
  if (brand == null || brand.isEmpty) {
    final deviceInfo = await DeviceService.getDeviceInfo();
    brand = (deviceInfo?['brand'] as String?)?.toLowerCase() ?? 'other';
  }
  final specs = PermissionService.loadSpecs(brand: brand);
  final missing = await PermissionService.getMissing(specs);
  return missing.length;
}
