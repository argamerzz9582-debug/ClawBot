import 'package:flutter/material.dart';
import 'package:ui/services/storage_service.dart';
import 'package:ui/constants/storage_keys.dart';
import 'package:ui/features/welcome/pages/welcome_page/widgets/auto_start_guide_bottom_sheet.dart';
import 'package:ui/services/special_permission.dart';

/// Permission level enumeration
/// For checking permissions by scene layer
enum PermissionLevel {
  /// Pets, half screen chat and reminders of the suspension display.
  overlayDisplay,

  /// Chat task execution: full-scale permissions
  fullExecution,
}

/// Definition of permission specification
/// Basic information and operating method names with permissions
class PermissionSpec {
  /// Permission unique identification
  final String id;

  /// Icon path
  final String iconPath;

  /// icon width
  final double iconWidth;

  /// Icon height
  final double iconHeight;

  /// Name of authority
  final String name;

  /// Permissions Description
  final String description;

  /// Open the method name of the permission setting (for spePermission.invokeMethod)
  final String openMethod;

  /// The method name for checking the permission status (for spePermission.invokeMethod)
  /// If it is empty and customCheckMethod is not provided, false is returned by default
  final String checkMethod;

  //Customized method of checking permission status (prioritization over checkMethod)
  /// If provided, permission status will be checked using this method instead of calling the native method
  final Future<bool> Function()? customCheckMethod;

  //Custom authorization processing methods (prior to openMethod)
  /// If provided, authorization will be processed using this method and BuildContext is required to display the pop-up window
  final Future<void> Function(BuildContext context)? customAuthMethod;

  //Additional information labels (e.g., "persistence")
  final String? infoLabel;

  /// Information label click callback
  final void Function()? onInfoClick;

  /// The hierarchical scenario for which this permission applies (for supplementing the layered ID whitelist)
  /// When this field is not empty, getPermissionsByLevel matches this permission by additional level
  final Set<PermissionLevel>? applicableLevels;

  const PermissionSpec({
    required this.id,
    required this.iconPath,
    required this.iconWidth,
    required this.iconHeight,
    required this.name,
    required this.description,
    required this.openMethod,
    this.checkMethod = '',
    this.customCheckMethod,
    this.customAuthMethod,
    this.infoLabel,
    this.onInfoClick,
    this.applicableLevels,
  });
}

/// Permissions Registry
/// Return the appropriate permissions list according to the device brand
class PermissionRegistry {
  PermissionRegistry._();

  /// Get a list of permissions for a specified brand
  ///
  /// [brand] Device brands such as 'huawei', 'xiaomi', 'oppo', 'vivo', etc.
  /// Return to the list of permission specifications required by the brand
  static List<PermissionSpec> getPermissions({
    required String brand,
    bool includeOptionalAdvanced = false,
  }) {
    // Basic permissions list (all brands general)
    final basePermissions = [
      PermissionSpec(
        id: 'overlay',
        iconPath: 'assets/welcome/permission_overlay.svg',
        iconWidth: 32.0,
        iconHeight: 32.0,
        name: 'Overlay Permission',
        description: 'Desktop overlay for quick access',
        openMethod: 'openOverlaySettings',
        checkMethod: 'isOverlayPermission',
      ),
      PermissionSpec(
        id: 'battery',
        iconPath: 'assets/welcome/permission_battery.svg',
        iconWidth: 32.0,
        iconHeight: 32.0,
        name: 'Allow background running',
        description: 'Keep running in background',
        openMethod: 'openBatteryOptimizationSettings',
        checkMethod: 'isBackgroundRunAllowed',
      ),
      PermissionSpec(
        id: 'installed_apps',
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32.0,
        iconHeight: 32.0,
        name: 'Installed Apps Access',
        description: 'Identify installed apps for app context',
        openMethod: 'openInstalledAppsSettings',
        checkMethod: 'isInstalledAppsPermissionGranted',
      ),
    ];
    final optionalPermissions = <PermissionSpec>[
      PermissionSpec(
        id: 'local_network',
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32.0,
        iconHeight: 32.0,
        name: 'Local network',
        description: 'Connect to computers, model providers and MCP services on your network (Android 17+)',
        openMethod: 'requestLocalNetworkPermission',
        checkMethod: 'isLocalNetworkPermissionGranted',
      ),
      PermissionSpec(
        id: 'shizuku',
        iconPath: 'assets/welcome/permission_installed_apps.svg',
        iconWidth: 32.0,
        iconHeight: 32.0,
        name: 'Shizuku Permission',
        description: 'Optional advanced system actions for the agent',
        openMethod: 'openShizukuDownloadOrApp',
        customCheckMethod: () async {
          final status = await getShizukuStatus();
          return status.isGranted;
        },
        customAuthMethod: (BuildContext context) async {
          await ensureShizukuPermission(context);
        },
      ),
    ];

    // Additional authority based on the brand
    final extraPermissions = _getExtraPermissions(brand);

    return [
      ...basePermissions,
      if (includeOptionalAdvanced) ...optionalPermissions,
      ...extraPermissions,
    ];
  }

  /// Get additional permissions for a specific brand
  static List<PermissionSpec> _getExtraPermissions(String brand) {
    // Turn the brand name into lowercase unified treatment
    final normalizedBrand = brand.toLowerCase();

    switch (normalizedBrand) {
      /// Build self-start permissions (Huawei and Honor models only)
      case 'honor':
        return [
          PermissionSpec(
            id: "appLaunch",
            iconPath: 'assets/welcome/permission_autostart.svg',
            iconWidth: 32.0,
            iconHeight: 32.0,
            name: 'App launch management',
            description: 'Prevent ClawBot from being killed by system',
            openMethod: 'openAutoStartSettings',
            applicableLevels: const {PermissionLevel.fullExecution},
            customCheckMethod: () async {
              return StorageService.getBool(
                    StorageKeys.autoStartPermissionGranted,
                  ) ??
                  false;
            },
            customAuthMethod: (BuildContext context) async {
              await AutoStartGuideBottomSheet.show(
                context,
                onGoToSettings: () async {
                  await spePermission.invokeMethod('openAutoStartSettings');
                },
                onCompleted: () async {
                  await StorageService.setBool(
                    StorageKeys.autoStartPermissionGranted,
                    true,
                  );
                },
              );
            },
          ),
        ];
      default:
        // Other brands have no additional permissions
        return [];
    }
  }

  /// Permissions corresponding to each permission level ID
  static const Map<PermissionLevel, List<String>> _levelPermissionIds = {
    PermissionLevel.overlayDisplay: ['overlay'],
    PermissionLevel.fullExecution: ['overlay', 'battery', 'installed_apps'],
  };

  /// Get permissions specifications according to permission level
  ///
  /// [brand] Equipment Brand
  /// [level] permission level
  /// Returns the list of permission specifications required for this level
  static List<PermissionSpec> getPermissionsByLevel({
    required String brand,
    required PermissionLevel level,
    bool includeOptionalAdvanced = false,
  }) {
    final allPermissions = getPermissions(
      brand: brand,
      includeOptionalAdvanced: includeOptionalAdvanced,
    );
    final requiredIds = _levelPermissionIds[level] ?? [];
    return allPermissions
        .where(
          (spec) =>
              requiredIds.contains(spec.id) ||
              (spec.applicableLevels?.contains(level) ?? false),
        )
        .toList();
  }
}
