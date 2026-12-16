class StorageKeys {
  StorageKeys._(); // Private constructor to prevent instantiation

  // ==================== Application status Keys ====================
  //Whether the guide page is complete
  static const String welcomeCompleted = 'welcome_completed';

  /// Did not log in to the account at the time of startup to indicate whether you have selected to no longer remind
  static const String startupAccountPromptDismissed =
      'startup_account_prompt_dismissed';

  /// Has the self-start permission been manually confirmed?
  static const String autoStartPermissionGranted =
      'auto_start_permission_granted';

  /// Termux The terminal capability has been manually confirmed on the boot page
  static const String termuxPermissionGranted = 'termux_permission_granted';
}
