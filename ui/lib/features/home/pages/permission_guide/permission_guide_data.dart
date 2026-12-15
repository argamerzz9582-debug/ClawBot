import 'package:ui/services/device_service.dart';

class PermissionGuideStep {
  final String title;
  final String description;
  final String? imageAssetPath;

  const PermissionGuideStep({
    required this.title,
    required this.description,
    this.imageAssetPath,
  });
}

class PermissionGuideBrandInfo {
  final String id;
  final String name;
  final String osLabel;
  final List<String> aliases;

  const PermissionGuideBrandInfo({
    required this.id,
    required this.name,
    required this.osLabel,
    required this.aliases,
  });
}

class PermissionGuideTopicInfo {
  final String id;
  final String title;
  final String subtitle;
  final String iconPath;
  final String openMethod;
  final Set<String>? supportedBrands;
  final Map<String, List<PermissionGuideStep>> brandSteps;

  const PermissionGuideTopicInfo({
    required this.id,
    required this.title,
    required this.subtitle,
    required this.iconPath,
    required this.openMethod,
    required this.brandSteps,
    this.supportedBrands,
  });

  bool supportsBrand(String brandId) {
    return supportedBrands == null || supportedBrands!.contains(brandId);
  }

  List<PermissionGuideStep> stepsFor(String brandId) {
    return brandSteps[brandId] ?? brandSteps['other'] ?? const [];
  }
}

class PermissionGuideRepository {
  PermissionGuideRepository._();

  static const List<PermissionGuideBrandInfo> brands = [
    PermissionGuideBrandInfo(
      id: 'huawei',
      name: 'Huawei',
      osLabel: 'HarmonyOS 4.0',
      aliases: ['huawei'],
    ),
    PermissionGuideBrandInfo(
      id: 'honor',
      name: 'Honor',
      osLabel: 'MagicOS 8.0',
      aliases: ['honor', 'honour'],
    ),
    PermissionGuideBrandInfo(
      id: 'xiaomi',
      name: 'Xiaomi',
      osLabel: 'HyperOS 2.0',
      aliases: ['xiaomi', 'redmi'],
    ),
    PermissionGuideBrandInfo(
      id: 'oppo',
      name: 'OPPO / OnePlus / realme',
      osLabel: 'ColorOS 16',
      aliases: ['oppo', 'oneplus', 'realme'],
    ),
    PermissionGuideBrandInfo(
      id: 'vivo',
      name: 'vivo / iQOO',
      osLabel: 'OriginOS 4',
      aliases: ['vivo', 'iqoo'],
    ),
    PermissionGuideBrandInfo(
      id: 'meizu',
      name: 'Meizu',
      osLabel: 'Flyme 10',
      aliases: ['meizu', '\u{9b45}\u{65cf}'],
    ),
    PermissionGuideBrandInfo(
      id: 'other',
      name: 'Other brands',
      osLabel: 'Android',
      aliases: [],
    ),
  ];

  static const List<PermissionGuideTopicInfo> _topics = [
    PermissionGuideTopicInfo(
      id: 'overlay',
      title: 'Overlay',
      subtitle: 'Allows ClawBot to display on the upper layer of other applications for easy evocating at any time.',
      iconPath: 'assets/welcome/permission_overlay.svg',
      openMethod: 'openOverlaySettings',
      brandSteps: {
        'oppo': [
          PermissionGuideStep(
            title: 'Click on "Suspension Window Permissions"',
            description: 'Click the permission on the permissions boot page of ClawBot, and the system will jump to the corresponding settings page.',
          ),
          PermissionGuideStep(
            title: 'The choice."ClawBot"',
            description: 'Find in the "Show upper layers of other applications" list and click on ClawBot.',
          ),
          PermissionGuideStep(
            title: 'Open the "Show above other applications" switch',
            description: 'After opening, the ClawBot can be displayed steadily in the foreground.',
          ),
        ],
        'huawei': [
          PermissionGuideStep(
            title: 'Click on "Suspension Window Permissions"',
            description: 'Click the permission on the permissions boot page of ClawBot, and the system will jump to the corresponding settings page.',
          ),
          PermissionGuideStep(
            title: 'Find it."ClawBot"',
            description: 'Find ClawBot in the suspension window management list and open permissions.',
          ),
        ],
        'honor': [
          PermissionGuideStep(
            title: 'Click on "Suspension Window Permissions"',
            description: 'Click the permission on the permissions boot page of ClawBot, and the system will jump to the settings page.',
          ),
          PermissionGuideStep(title: 'Open the suspension window permissions', description: 'Find the ClawBot and open the suspension window switch.'),
        ],
        'xiaomi': [
          PermissionGuideStep(
            title: 'Click on "Suspension Window Permissions"',
            description: 'Click the permission on the permissions boot page of ClawBot, and the system will jump to the settings page.',
          ),
          PermissionGuideStep(
            title: 'Open the suspension window permissions',
            description: 'Find the ClawBot and turn on the "Show the suspended window" switch.',
          ),
        ],
        'vivo': [
          PermissionGuideStep(
            title: 'Click on "Suspension Window Permissions"',
            description: 'Click the permission on the permissions boot page of ClawBot, and the system will jump to the settings page.',
          ),
          PermissionGuideStep(
            title: 'Allows display on the upper level of other applications',
            description: 'Find the ClawBot and open the suspension window permission.',
          ),
        ],
        'other': [
          PermissionGuideStep(title: 'Open the system settings', description: 'Go to the mobile phone "Settings" application.'),
          PermissionGuideStep(title: 'Enter application management', description: 'Find the "App" or "App Management" portal.'),
          PermissionGuideStep(
            title: 'Open the suspension window permissions',
            description: 'Find ClawBot and open the "Suspension Window" or "Show on the upper layer of other applications" in the permission settings.',
          ),
        ],
      },
    ),
    PermissionGuideTopicInfo(
      id: 'battery',
      title: 'Background operation / Battery optimization',
      subtitle: 'Prevent the system from recycling ClawBot prematurely, ensuring background operation and arousing stability.',
      iconPath: 'assets/welcome/permission_battery.svg',
      openMethod: 'openBatteryOptimizationSettings',
      supportedBrands: {'oppo', 'xiaomi', 'vivo', 'meizu', 'other'},
      brandSteps: {
        'oppo': [
          PermissionGuideStep(title: 'Open the settings', description: 'Go to the mobile phone "Settings" application.'),
          PermissionGuideStep(
            title: 'Go to the "Battery" setting',
            description: 'Find and click on the "Battery" option on the Settings page.',
          ),
          PermissionGuideStep(
            title: 'Click on "More Battery Settings"',
            description: 'Swipe down to find the "More Battery Settings" option.',
          ),
          PermissionGuideStep(
            title: 'Enter "Optimize the use of application power"',
            description: 'Click "Optimize the use of application power" to enter the application list.',
          ),
          PermissionGuideStep(
            title: 'Set ClawBot to "not optimize"',
            description: 'Find the ClawBot and set it to "No optimization", and the system will not easily restrict the back-end operation.',
          ),
        ],
        'xiaomi': [
          PermissionGuideStep(title: 'Open the settings', description: 'Go to the mobile phone "Settings" application.'),
          PermissionGuideStep(
            title: 'Go to "App Settings"',
            description: 'Click on "App Settings" and continue into "App Management".',
          ),
          PermissionGuideStep(title: 'Find the ClawBot', description: 'Find in the list of apps and click on ClawBot.'),
          PermissionGuideStep(
            title: 'Setting up a "saving strategy"',
            description: 'Click on "Restriction Strategy" and select "Unlimited".',
          ),
        ],
        'vivo': [
          PermissionGuideStep(title: 'Open the settings', description: 'Go to the mobile phone "Settings" application.'),
          PermissionGuideStep(
            title: 'Go to the "Battery" setting',
            description: 'Click on "Battery" and then enter the "back-end power consumption management".',
          ),
          PermissionGuideStep(
            title: 'Set ClawBot to "Allow High Power Consumption"',
            description: 'To find the ClawBot, select "Allow high power consumption to run in the background."',
          ),
        ],
        'other': [
          PermissionGuideStep(title: 'Open the system settings', description: 'Go to the mobile phone "Settings" application.'),
          PermissionGuideStep(
            title: 'Find battery or power management',
            description: 'Find "Battery", "Power Management" or "Backend Management."',
          ),
          PermissionGuideStep(
            title: 'Allowing the background to run',
            description: 'Find the ClawBot, set to the background to allow running, no optimization, or unlimited, and check the self-start permissions at the same time.',
          ),
        ],
      },
    ),
    PermissionGuideTopicInfo(
      id: 'appLaunch',
      title: 'Application Start Management',
      subtitle: 'Huawei/Glory models are common additional life settings, and it is recommended to check with the background running permissions.',
      iconPath: 'assets/welcome/permission_autostart.svg',
      openMethod: 'openAutoStartSettings',
      supportedBrands: {'huawei', 'honor'},
      brandSteps: {
        'huawei': [
          PermissionGuideStep(
            title: 'Open the settings',
            description: 'Go to the mobile phone "Settings" application.',
            imageAssetPath: 'assets/welcome/auto_start_guide_1.png',
          ),
          PermissionGuideStep(
            title: 'Search for "Application Start Management"',
            description: 'Find "App Start Management" by searching or in "Apps and Services."',
            imageAssetPath: 'assets/welcome/auto_start_guide_2.png',
          ),
          PermissionGuideStep(
            title: 'Set ClawBot to manual management',
            description: 'Turn off automatic management and turn on permission to start self-start, allow association to start, and allow background activity.',
            imageAssetPath: 'assets/welcome/auto_start_guide_3.png',
          ),
        ],
        'honor': [
          PermissionGuideStep(
            title: 'Open the settings',
            description: 'Go to the mobile phone "Settings" application.',
            imageAssetPath: 'assets/welcome/auto_start_guide_1.png',
          ),
          PermissionGuideStep(
            title: 'Search for "Application Start Management"',
            description: 'Find "App Start Management" through a search or at the system administration portal.',
            imageAssetPath: 'assets/welcome/auto_start_guide_2.png',
          ),
          PermissionGuideStep(
            title: 'Turn off automatic management and let go of everything',
            description: 'Turn off automatic management after finding the ClawBot, ensuring that all background activity-related switches are turned on.',
            imageAssetPath: 'assets/welcome/auto_start_guide_3.png',
          ),
        ],
      },
    ),
  ];

  static PermissionGuideBrandInfo brandInfo(String brandId) {
    final normalized = normalizeBrandId(brandId);
    for (final brand in brands) {
      if (brand.id == normalized) {
        return brand;
      }
    }
    return brands.last;
  }

  static List<PermissionGuideBrandInfo> selectableBrands() {
    return brands;
  }

  static String normalizeBrandId(String? rawBrand) {
    final raw = (rawBrand ?? '').trim().toLowerCase();
    if (raw.isEmpty) {
      return 'other';
    }

    for (final brand in brands) {
      if (brand.id == raw) {
        return brand.id;
      }
      for (final alias in brand.aliases) {
        if (raw.contains(alias)) {
          return brand.id;
        }
      }
    }
    return 'other';
  }

  static String normalizeDeviceBrand(Map<String, dynamic>? deviceInfo) {
    if (deviceInfo == null) {
      return 'other';
    }
    final joined = [
      deviceInfo['manufacturer'],
      deviceInfo['brand'],
      deviceInfo['model'],
    ].whereType<String>().join(' ').toLowerCase();
    return normalizeBrandId(joined);
  }

  static Future<String> detectCurrentBrand() async {
    try {
      final info = await DeviceService.getDeviceInfo();
      return normalizeDeviceBrand(info);
    } catch (_) {
      return 'other';
    }
  }

  static List<PermissionGuideTopicInfo> topicsForBrand(String brandId) {
    final normalized = normalizeBrandId(brandId);
    final topics = <PermissionGuideTopicInfo>[];
    for (final topic in _topics) {
      if (topic.supportsBrand(normalized)) {
        topics.add(topic);
      }
    }
    return topics;
  }

  static PermissionGuideTopicInfo? topicById(String topicId) {
    for (final topic in _topics) {
      if (topic.id == topicId) {
        return topic;
      }
    }
    return null;
  }
}
