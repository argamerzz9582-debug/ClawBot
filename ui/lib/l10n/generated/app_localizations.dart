import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'app_localizations_ar.dart';
import 'app_localizations_en.dart';
import 'app_localizations_pt.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of AppLocalizations
/// returned by `AppLocalizations.of(context)`.
///
/// Applications need to include `AppLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'generated/app_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: AppLocalizations.localizationsDelegates,
///   supportedLocales: AppLocalizations.supportedLocales,
///   home: MyApplicationHome(),
/// );
/// ```
///
/// ## Update pubspec.yaml
///
/// Please make sure to update your pubspec.yaml to include the following
/// packages:
///
/// ```yaml
/// dependencies:
///   # Internationalization support.
///   flutter_localizations:
///     sdk: flutter
///   intl: any # Use the pinned version from flutter_localizations
///
///   # Rest of dependencies
/// ```
///
/// ## iOS Applications
///
/// iOS applications define key application metadata, including supported
/// locales, in an Info.plist file that is built into the application bundle.
/// To configure the locales supported by your app, you’ll need to edit this
/// file.
///
/// First, open your project’s ios/Runner.xcworkspace Xcode workspace file.
/// Then, in the Project Navigator, open the Info.plist file under the Runner
/// project’s Runner folder.
///
/// Next, select the Information Property List item, select Add Item from the
/// Editor menu, then select Localizations from the pop-up menu.
///
/// Select and expand the newly-created Localizations item then, for each
/// locale your application supports, add a new item and select the locale
/// you wish to add from the pop-up menu in the Value field. This list should
/// be consistent with the languages listed in the AppLocalizations.supportedLocales
/// property.
abstract class AppLocalizations {
  AppLocalizations(String locale)
    : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static AppLocalizations? of(BuildContext context) {
    return Localizations.of<AppLocalizations>(context, AppLocalizations);
  }

  static const LocalizationsDelegate<AppLocalizations> delegate =
      _AppLocalizationsDelegate();

  /// A list of this localizations delegate along with the default localizations
  /// delegates.
  ///
  /// Returns a list of localizations delegates containing this delegate along with
  /// GlobalMaterialLocalizations.delegate, GlobalCupertinoLocalizations.delegate,
  /// and GlobalWidgetsLocalizations.delegate.
  ///
  /// Additional delegates can be added by appending to this list in
  /// MaterialApp. This list does not have to be used at all if a custom list
  /// of delegates is preferred or required.
  static const List<LocalizationsDelegate<dynamic>> localizationsDelegates =
      <LocalizationsDelegate<dynamic>>[
        delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
      ];

  /// A list of this localizations delegate's supported locales.
  static const List<Locale> supportedLocales = <Locale>[
    Locale('ar'),
    Locale('en'),
    Locale('pt'),
  ];

  /// No description provided for @memoryShortRetention.
  ///
  /// In en, this message translates to:
  /// **'Short-term memories stay on this device without automatic expiry. Long-press an entry to delete it or select several to delete.'**
  String get memoryShortRetention;

  /// No description provided for @memoryShortDeleteConfirm.
  ///
  /// In en, this message translates to:
  /// **'Delete short-term memories?'**
  String get memoryShortDeleteConfirm;

  /// No description provided for @memoryShortDeleteScope.
  ///
  /// In en, this message translates to:
  /// **'Permanently deletes only the selected short-term entries and their search index. Chat history, original quick notes, extracted long-term memories, and the current conversation context are preserved.'**
  String get memoryShortDeleteScope;

  /// No description provided for @memoryShortDeleteFailed.
  ///
  /// In en, this message translates to:
  /// **'Deletion was not completed. The list has been refreshed; select the entries again and retry.'**
  String get memoryShortDeleteFailed;

  /// No description provided for @memoryShortDeleted.
  ///
  /// In en, this message translates to:
  /// **'Short-term memories deleted'**
  String get memoryShortDeleted;

  /// No description provided for @appName.
  ///
  /// In en, this message translates to:
  /// **'ClawBot'**
  String get appName;

  /// No description provided for @brandName.
  ///
  /// In en, this message translates to:
  /// **'ClawBot'**
  String get brandName;

  /// No description provided for @brandNameEnglish.
  ///
  /// In en, this message translates to:
  /// **'ClawBot'**
  String get brandNameEnglish;

  /// No description provided for @commonLoading.
  ///
  /// In en, this message translates to:
  /// **'Loading'**
  String get commonLoading;

  /// No description provided for @homeDrawerSearchHint.
  ///
  /// In en, this message translates to:
  /// **'Search'**
  String get homeDrawerSearchHint;

  /// No description provided for @homeDrawerClearSearch.
  ///
  /// In en, this message translates to:
  /// **'Clear search'**
  String get homeDrawerClearSearch;

  /// No description provided for @themeModeTitle.
  ///
  /// In en, this message translates to:
  /// **'Theme Mode'**
  String get themeModeTitle;

  /// No description provided for @themeModeSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Switch between light, dark, or system appearance'**
  String get themeModeSubtitle;

  /// No description provided for @themeModeLight.
  ///
  /// In en, this message translates to:
  /// **'Light'**
  String get themeModeLight;

  /// No description provided for @themeModeDark.
  ///
  /// In en, this message translates to:
  /// **'Dark'**
  String get themeModeDark;

  /// No description provided for @themeModeSystem.
  ///
  /// In en, this message translates to:
  /// **'System'**
  String get themeModeSystem;

  /// No description provided for @languageTitle.
  ///
  /// In en, this message translates to:
  /// **'Language'**
  String get languageTitle;

  /// No description provided for @languageSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Choose the display language for the app UI, agent prompts, and tool text'**
  String get languageSubtitle;

  /// No description provided for @languageFollowSystem.
  ///
  /// In en, this message translates to:
  /// **'System'**
  String get languageFollowSystem;

  /// No description provided for @languageEnglish.
  ///
  /// In en, this message translates to:
  /// **'English'**
  String get languageEnglish;

  /// No description provided for @languagePortugueseBr.
  ///
  /// In en, this message translates to:
  /// **'Português (Brasil)'**
  String get languagePortugueseBr;

  /// No description provided for @languageArabic.
  ///
  /// In en, this message translates to:
  /// **'العربية'**
  String get languageArabic;

  /// No description provided for @settingsTitle.
  ///
  /// In en, this message translates to:
  /// **'Settings'**
  String get settingsTitle;

  /// No description provided for @settingsSectionModelMemory.
  ///
  /// In en, this message translates to:
  /// **'Models & Memory'**
  String get settingsSectionModelMemory;

  /// No description provided for @settingsSectionServiceEnvironment.
  ///
  /// In en, this message translates to:
  /// **'Services & Environment'**
  String get settingsSectionServiceEnvironment;

  /// No description provided for @settingsSectionExperienceAppearance.
  ///
  /// In en, this message translates to:
  /// **'Experience & Appearance'**
  String get settingsSectionExperienceAppearance;

  /// No description provided for @settingsSectionPermissionInfo.
  ///
  /// In en, this message translates to:
  /// **'Permissions & Info'**
  String get settingsSectionPermissionInfo;

  /// No description provided for @settingsModelProviderTitle.
  ///
  /// In en, this message translates to:
  /// **'Model Providers'**
  String get settingsModelProviderTitle;

  /// No description provided for @settingsModelProviderSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Configure model endpoints, API keys, and model lists'**
  String get settingsModelProviderSubtitle;

  /// No description provided for @settingsSceneModelTitle.
  ///
  /// In en, this message translates to:
  /// **'Scene Model Config'**
  String get settingsSceneModelTitle;

  /// No description provided for @settingsSceneModelSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Bind models by scene and use the default model for unbound scenes'**
  String get settingsSceneModelSubtitle;

  /// No description provided for @settingsWorkspaceMemoryTitle.
  ///
  /// In en, this message translates to:
  /// **'Workspace Memory'**
  String get settingsWorkspaceMemoryTitle;

  /// No description provided for @settingsWorkspaceMemoryLoading.
  ///
  /// In en, this message translates to:
  /// **'Loading...'**
  String get settingsWorkspaceMemoryLoading;

  /// No description provided for @settingsWorkspaceMemoryEnabled.
  ///
  /// In en, this message translates to:
  /// **'Workspace memory enabled (embedding retrieval available)'**
  String get settingsWorkspaceMemoryEnabled;

  /// No description provided for @settingsWorkspaceMemoryLexical.
  ///
  /// In en, this message translates to:
  /// **'Use workspace memory (currently lexical retrieval)'**
  String get settingsWorkspaceMemoryLexical;

  /// No description provided for @settingsMcpToolsTitle.
  ///
  /// In en, this message translates to:
  /// **'MCP Tools'**
  String get settingsMcpToolsTitle;

  /// No description provided for @settingsMcpToolsSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Add, enable, and manage remote MCP services'**
  String get settingsMcpToolsSubtitle;

  /// No description provided for @settingsLocalServiceTitle.
  ///
  /// In en, this message translates to:
  /// **'Local Service'**
  String get settingsLocalServiceTitle;

  /// No description provided for @settingsLocalServiceSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Access ClawBot MCP and webchat over your local network'**
  String get settingsLocalServiceSubtitle;

  /// No description provided for @settingsAlpineTitle.
  ///
  /// In en, this message translates to:
  /// **'Terminal Environment'**
  String get settingsAlpineTitle;

  /// No description provided for @settingsAlpineSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Choose and manage the built-in Alpine or Ubuntu terminal system'**
  String get settingsAlpineSubtitle;

  /// No description provided for @settingsHideRecentsTitle.
  ///
  /// In en, this message translates to:
  /// **'Hide from Recents'**
  String get settingsHideRecentsTitle;

  /// No description provided for @settingsHideRecentsSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Hide the app from the recent tasks list when enabled'**
  String get settingsHideRecentsSubtitle;

  /// No description provided for @settingsRecentConversationsOnlyTitle.
  ///
  /// In en, this message translates to:
  /// **'Show Only Recent 7-Day Conversations'**
  String get settingsRecentConversationsOnlyTitle;

  /// No description provided for @settingsRecentConversationsOnlySubtitle.
  ///
  /// In en, this message translates to:
  /// **'Automatically archive conversations not updated for over 7 days to speed up the sidebar'**
  String get settingsRecentConversationsOnlySubtitle;

  /// No description provided for @settingsAlarmTitle.
  ///
  /// In en, this message translates to:
  /// **'Alarm Settings'**
  String get settingsAlarmTitle;

  /// No description provided for @settingsAlarmSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Configure the default ringtone, a local mp3, or an mp3 URL'**
  String get settingsAlarmSubtitle;

  /// No description provided for @settingsAppearanceTitle.
  ///
  /// In en, this message translates to:
  /// **'Appearance'**
  String get settingsAppearanceTitle;

  /// No description provided for @settingsAppearanceSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Configure theme mode, language, shared background, chat font size, and text color'**
  String get settingsAppearanceSubtitle;

  /// No description provided for @settingsVibrationTitle.
  ///
  /// In en, this message translates to:
  /// **'Vibration Feedback'**
  String get settingsVibrationTitle;

  /// No description provided for @settingsVibrationSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Use vibration to signal task progress while executing'**
  String get settingsVibrationSubtitle;

  /// No description provided for @settingsIndependentSendButtonTitle.
  ///
  /// In en, this message translates to:
  /// **'Independent Send Button'**
  String get settingsIndependentSendButtonTitle;

  /// No description provided for @settingsIndependentSendButtonSubtitle.
  ///
  /// In en, this message translates to:
  /// **'When enabled, Enter creates a new line; when disabled, Enter sends the message directly'**
  String get settingsIndependentSendButtonSubtitle;

  /// No description provided for @settingsHabitualHandTitle.
  ///
  /// In en, this message translates to:
  /// **'Dominant Hand'**
  String get settingsHabitualHandTitle;

  /// No description provided for @settingsHabitualHandSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Changes the swipe direction for chat history menus'**
  String get settingsHabitualHandSubtitle;

  /// No description provided for @settingsHabitualHandLeft.
  ///
  /// In en, this message translates to:
  /// **'Left'**
  String get settingsHabitualHandLeft;

  /// No description provided for @settingsHabitualHandRight.
  ///
  /// In en, this message translates to:
  /// **'Right'**
  String get settingsHabitualHandRight;

  /// No description provided for @settingsAboutTitle.
  ///
  /// In en, this message translates to:
  /// **'About ClawBot'**
  String get settingsAboutTitle;

  /// No description provided for @settingsHideRecentsFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update hide-from-recents'**
  String get settingsHideRecentsFailed;

  /// No description provided for @settingsSaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save settings'**
  String get settingsSaveFailed;

  /// No description provided for @settingsMcpEnabledToast.
  ///
  /// In en, this message translates to:
  /// **'MCP enabled: {endpoint}'**
  String settingsMcpEnabledToast(Object endpoint);

  /// No description provided for @settingsMcpDisabledToast.
  ///
  /// In en, this message translates to:
  /// **'MCP disabled'**
  String get settingsMcpDisabledToast;

  /// No description provided for @settingsMcpToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to toggle MCP'**
  String get settingsMcpToggleFailed;

  /// No description provided for @settingsCopiedAddress.
  ///
  /// In en, this message translates to:
  /// **'Address copied'**
  String get settingsCopiedAddress;

  /// No description provided for @settingsCopiedToken.
  ///
  /// In en, this message translates to:
  /// **'Token copied'**
  String get settingsCopiedToken;

  /// No description provided for @settingsTokenRefreshed.
  ///
  /// In en, this message translates to:
  /// **'Token refreshed'**
  String get settingsTokenRefreshed;

  /// No description provided for @settingsTokenRefreshFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to refresh token'**
  String get settingsTokenRefreshFailed;

  /// No description provided for @settingsMcpLocalService.
  ///
  /// In en, this message translates to:
  /// **'Local Service'**
  String get settingsMcpLocalService;

  /// No description provided for @settingsMcpAddress.
  ///
  /// In en, this message translates to:
  /// **'Address'**
  String get settingsMcpAddress;

  /// No description provided for @settingsMcpToken.
  ///
  /// In en, this message translates to:
  /// **'Token'**
  String get settingsMcpToken;

  /// No description provided for @settingsNotGenerated.
  ///
  /// In en, this message translates to:
  /// **'Not generated'**
  String get settingsNotGenerated;

  /// No description provided for @settingsCopyAddress.
  ///
  /// In en, this message translates to:
  /// **'Copy Address'**
  String get settingsCopyAddress;

  /// No description provided for @settingsCopyToken.
  ///
  /// In en, this message translates to:
  /// **'Copy Token'**
  String get settingsCopyToken;

  /// No description provided for @settingsRefreshToken.
  ///
  /// In en, this message translates to:
  /// **'Refresh Token'**
  String get settingsRefreshToken;

  /// No description provided for @settingsMcpSecurityNotice.
  ///
  /// In en, this message translates to:
  /// **'Use the local MCP service on the same LAN with Authorization: Bearer <Token>, and avoid exposing the address or token to the public internet.'**
  String get settingsMcpSecurityNotice;

  /// No description provided for @settingsInstalledAppsPermissionFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to request installed apps permission'**
  String get settingsInstalledAppsPermissionFailed;

  /// No description provided for @appearanceTitle.
  ///
  /// In en, this message translates to:
  /// **'Appearance'**
  String get appearanceTitle;

  /// No description provided for @appearanceAppIconTitle.
  ///
  /// In en, this message translates to:
  /// **'App Icon'**
  String get appearanceAppIconTitle;

  /// No description provided for @appearanceAppIconSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Change the launcher icon, splash animation, and in-app icon together.'**
  String get appearanceAppIconSubtitle;

  /// No description provided for @appearanceAppIconSparkle.
  ///
  /// In en, this message translates to:
  /// **'AI Sparkle'**
  String get appearanceAppIconSparkle;

  /// No description provided for @appearanceAppIconDot.
  ///
  /// In en, this message translates to:
  /// **'Live Dot'**
  String get appearanceAppIconDot;

  /// No description provided for @appearanceAppIconCursor.
  ///
  /// In en, this message translates to:
  /// **'Terminal Cursor'**
  String get appearanceAppIconCursor;

  /// No description provided for @appearanceAppIconWave.
  ///
  /// In en, this message translates to:
  /// **'Listening Wave'**
  String get appearanceAppIconWave;

  /// No description provided for @appearanceAppIconOpen.
  ///
  /// In en, this message translates to:
  /// **'Open Ring'**
  String get appearanceAppIconOpen;

  /// No description provided for @appearanceAppIconClassic.
  ///
  /// In en, this message translates to:
  /// **'Classic Ear'**
  String get appearanceAppIconClassic;

  /// No description provided for @appearanceAppIconDefault.
  ///
  /// In en, this message translates to:
  /// **'Default'**
  String get appearanceAppIconDefault;

  /// No description provided for @appearanceAppIconUpdateFailed.
  ///
  /// In en, this message translates to:
  /// **'Couldn’t change the app icon. Try again.'**
  String get appearanceAppIconUpdateFailed;

  /// No description provided for @appearanceAutoSaving.
  ///
  /// In en, this message translates to:
  /// **'Saving changes…'**
  String get appearanceAutoSaving;

  /// No description provided for @appearanceAutosaveHint.
  ///
  /// In en, this message translates to:
  /// **'Changes are saved automatically'**
  String get appearanceAutosaveHint;

  /// No description provided for @appearanceBackgroundSource.
  ///
  /// In en, this message translates to:
  /// **'Background Source'**
  String get appearanceBackgroundSource;

  /// No description provided for @appearancePreview.
  ///
  /// In en, this message translates to:
  /// **'Preview'**
  String get appearancePreview;

  /// No description provided for @appearanceAdjustments.
  ///
  /// In en, this message translates to:
  /// **'Adjustments'**
  String get appearanceAdjustments;

  /// No description provided for @appearancePreviewChat.
  ///
  /// In en, this message translates to:
  /// **'Chat'**
  String get appearancePreviewChat;

  /// No description provided for @appearancePreviewWorkspace.
  ///
  /// In en, this message translates to:
  /// **'Workspace'**
  String get appearancePreviewWorkspace;

  /// No description provided for @appearanceEnableBackground.
  ///
  /// In en, this message translates to:
  /// **'Enable background image'**
  String get appearanceEnableBackground;

  /// No description provided for @appearanceEnableBackgroundSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Apply it to both Chat and Workspace pages and save automatically'**
  String get appearanceEnableBackgroundSubtitle;

  /// No description provided for @appearanceSourceLocal.
  ///
  /// In en, this message translates to:
  /// **'Local Image'**
  String get appearanceSourceLocal;

  /// No description provided for @appearanceSourceRemote.
  ///
  /// In en, this message translates to:
  /// **'Image URL'**
  String get appearanceSourceRemote;

  /// No description provided for @appearanceNoLocalImage.
  ///
  /// In en, this message translates to:
  /// **'No local image selected yet'**
  String get appearanceNoLocalImage;

  /// No description provided for @appearancePickImage.
  ///
  /// In en, this message translates to:
  /// **'Choose Image'**
  String get appearancePickImage;

  /// No description provided for @appearanceRepickImage.
  ///
  /// In en, this message translates to:
  /// **'Choose Again'**
  String get appearanceRepickImage;

  /// No description provided for @appearanceRemoteImageUrl.
  ///
  /// In en, this message translates to:
  /// **'Image URL'**
  String get appearanceRemoteImageUrl;

  /// No description provided for @appearanceRemoteImageUrlHint.
  ///
  /// In en, this message translates to:
  /// **'https://example.com/background.jpg'**
  String get appearanceRemoteImageUrlHint;

  /// No description provided for @appearanceBackgroundBlur.
  ///
  /// In en, this message translates to:
  /// **'Background Blur'**
  String get appearanceBackgroundBlur;

  /// No description provided for @appearanceBackgroundBlurSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Adjust the blur of the overlay above the image'**
  String get appearanceBackgroundBlurSubtitle;

  /// No description provided for @appearanceOverlayIntensity.
  ///
  /// In en, this message translates to:
  /// **'Overlay Strength'**
  String get appearanceOverlayIntensity;

  /// No description provided for @appearanceOverlayIntensitySubtitle.
  ///
  /// In en, this message translates to:
  /// **'Increase the unified overlay to make the UI cleaner'**
  String get appearanceOverlayIntensitySubtitle;

  /// No description provided for @appearanceOverlayBrightness.
  ///
  /// In en, this message translates to:
  /// **'Overlay Brightness'**
  String get appearanceOverlayBrightness;

  /// No description provided for @appearanceOverlayBrightnessSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Brighten or darken the overlay without modifying the image itself'**
  String get appearanceOverlayBrightnessSubtitle;

  /// No description provided for @appearanceChatTextSize.
  ///
  /// In en, this message translates to:
  /// **'Chat Text Size'**
  String get appearanceChatTextSize;

  /// No description provided for @appearanceChatTextSizeSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Only affects user messages, AI replies, and the thinking panel'**
  String get appearanceChatTextSizeSubtitle;

  /// No description provided for @appearanceTextColorTitle.
  ///
  /// In en, this message translates to:
  /// **'Chat Text Color'**
  String get appearanceTextColorTitle;

  /// No description provided for @appearanceTextColorSubtitle.
  ///
  /// In en, this message translates to:
  /// **'By default it adapts to the background, or you can pin a custom color'**
  String get appearanceTextColorSubtitle;

  /// No description provided for @appearanceTextColorAuto.
  ///
  /// In en, this message translates to:
  /// **'Auto'**
  String get appearanceTextColorAuto;

  /// No description provided for @appearanceCustomColorLabel.
  ///
  /// In en, this message translates to:
  /// **'Custom Color'**
  String get appearanceCustomColorLabel;

  /// No description provided for @appearanceCustomColorHint.
  ///
  /// In en, this message translates to:
  /// **'#FFFFFF or #FF112233'**
  String get appearanceCustomColorHint;

  /// No description provided for @appearancePreviewTip.
  ///
  /// In en, this message translates to:
  /// **'You can drag the image and pinch to zoom in the preview above. The preview stays close to the actual effect.'**
  String get appearancePreviewTip;

  /// No description provided for @appearanceColorWhite.
  ///
  /// In en, this message translates to:
  /// **'White'**
  String get appearanceColorWhite;

  /// No description provided for @appearanceColorDarkGray.
  ///
  /// In en, this message translates to:
  /// **'Dark Gray'**
  String get appearanceColorDarkGray;

  /// No description provided for @appearanceColorLightBlue.
  ///
  /// In en, this message translates to:
  /// **'Light Blue'**
  String get appearanceColorLightBlue;

  /// No description provided for @appearanceColorNavy.
  ///
  /// In en, this message translates to:
  /// **'Navy'**
  String get appearanceColorNavy;

  /// No description provided for @appearanceColorTeal.
  ///
  /// In en, this message translates to:
  /// **'Teal'**
  String get appearanceColorTeal;

  /// No description provided for @appearanceColorWarmYellow.
  ///
  /// In en, this message translates to:
  /// **'Warm Yellow'**
  String get appearanceColorWarmYellow;

  /// No description provided for @appearanceInvalidHttpUrl.
  ///
  /// In en, this message translates to:
  /// **'Enter a valid http(s) image URL'**
  String get appearanceInvalidHttpUrl;

  /// No description provided for @appearanceInvalidHexColor.
  ///
  /// In en, this message translates to:
  /// **'Enter #RRGGBB or #AARRGGBB'**
  String get appearanceInvalidHexColor;

  /// No description provided for @appearanceInvalidHexColorFormat.
  ///
  /// In en, this message translates to:
  /// **'Invalid color code'**
  String get appearanceInvalidHexColorFormat;

  /// No description provided for @appearancePickImageFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to pick image: {error}'**
  String appearancePickImageFailed(Object error);

  /// No description provided for @appearancePickLocalImageFirst.
  ///
  /// In en, this message translates to:
  /// **'Select a local image first'**
  String get appearancePickLocalImageFirst;

  /// No description provided for @appearanceLocalImageMissing.
  ///
  /// In en, this message translates to:
  /// **'The local image no longer exists. Please choose it again'**
  String get appearanceLocalImageMissing;

  /// No description provided for @appearanceAutosaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Auto-save failed: {error}'**
  String appearanceAutosaveFailed(Object error);

  /// No description provided for @chatToolCalling.
  ///
  /// In en, this message translates to:
  /// **'Calling tool'**
  String get chatToolCalling;

  /// No description provided for @chatFallbackReply.
  ///
  /// In en, this message translates to:
  /// **'I can't generate a reply right now. Please try again.'**
  String get chatFallbackReply;

  /// No description provided for @chatPermissionRequired.
  ///
  /// In en, this message translates to:
  /// **'Permissions must be enabled before running tasks'**
  String get chatPermissionRequired;

  /// No description provided for @chatPermissionRequiredWithNames.
  ///
  /// In en, this message translates to:
  /// **'Enable these permissions before running tasks: {names}'**
  String chatPermissionRequiredWithNames(Object names);

  /// No description provided for @chatRecentTerminalOutputNotice.
  ///
  /// In en, this message translates to:
  /// **'[Only the most recent terminal output is shown] '**
  String get chatRecentTerminalOutputNotice;

  /// No description provided for @chatUserPrefix.
  ///
  /// In en, this message translates to:
  /// **'User: {text} '**
  String chatUserPrefix(Object text);

  /// No description provided for @permissionOverlay.
  ///
  /// In en, this message translates to:
  /// **'Overlay'**
  String get permissionOverlay;

  /// No description provided for @permissionInstalledApps.
  ///
  /// In en, this message translates to:
  /// **'Installed Apps Access'**
  String get permissionInstalledApps;

  /// No description provided for @permissionPublicStorage.
  ///
  /// In en, this message translates to:
  /// **'Public Storage Access'**
  String get permissionPublicStorage;

  /// No description provided for @browserOverlayTitle.
  ///
  /// In en, this message translates to:
  /// **'Agent Browser'**
  String get browserOverlayTitle;

  /// No description provided for @browserOverlayClose.
  ///
  /// In en, this message translates to:
  /// **'Close browser window'**
  String get browserOverlayClose;

  /// No description provided for @browserOverlayUnsupported.
  ///
  /// In en, this message translates to:
  /// **'Browser tool view is not supported on this platform yet'**
  String get browserOverlayUnsupported;

  /// No description provided for @networkErrorMessage.
  ///
  /// In en, this message translates to:
  /// **'Sorry, the network stumbled just now. Please try sending it again.'**
  String get networkErrorMessage;

  /// No description provided for @rateLimitErrorMessage.
  ///
  /// In en, this message translates to:
  /// **'ClawBot is busy right now. Please try again in a moment.'**
  String get rateLimitErrorMessage;

  /// No description provided for @chatHistoryArchivedTitle.
  ///
  /// In en, this message translates to:
  /// **'Archived Conversations'**
  String get chatHistoryArchivedTitle;

  /// No description provided for @chatHistoryTitle.
  ///
  /// In en, this message translates to:
  /// **'Chat History'**
  String get chatHistoryTitle;

  /// No description provided for @chatHistoryNoArchived.
  ///
  /// In en, this message translates to:
  /// **'No archived conversations'**
  String get chatHistoryNoArchived;

  /// No description provided for @chatHistoryEmpty.
  ///
  /// In en, this message translates to:
  /// **'No conversations yet'**
  String get chatHistoryEmpty;

  /// No description provided for @chatHistoryArchivedToast.
  ///
  /// In en, this message translates to:
  /// **'Archived'**
  String get chatHistoryArchivedToast;

  /// No description provided for @chatHistoryUnarchivedToast.
  ///
  /// In en, this message translates to:
  /// **'Moved out of archive'**
  String get chatHistoryUnarchivedToast;

  /// No description provided for @chatHistoryArchiveFailed.
  ///
  /// In en, this message translates to:
  /// **'Couldn't archive the conversation'**
  String get chatHistoryArchiveFailed;

  /// No description provided for @chatHistoryUnarchiveFailed.
  ///
  /// In en, this message translates to:
  /// **'Couldn't restore the conversation'**
  String get chatHistoryUnarchiveFailed;

  /// No description provided for @chatHistoryArchiveHint.
  ///
  /// In en, this message translates to:
  /// **'Swipe left on a conversation to archive it'**
  String get chatHistoryArchiveHint;

  /// No description provided for @homeDrawerArchive.
  ///
  /// In en, this message translates to:
  /// **'Archive'**
  String get homeDrawerArchive;

  /// No description provided for @homeDrawerNewChat.
  ///
  /// In en, this message translates to:
  /// **'New conversation'**
  String get homeDrawerNewChat;

  /// No description provided for @webchatNoChats.
  ///
  /// In en, this message translates to:
  /// **'Start a new conversation'**
  String get webchatNoChats;

  /// No description provided for @memoryCenterTitle.
  ///
  /// In en, this message translates to:
  /// **'Memory Center'**
  String get memoryCenterTitle;

  /// No description provided for @memoryShortTermTitle.
  ///
  /// In en, this message translates to:
  /// **'Short-term Memory'**
  String get memoryShortTermTitle;

  /// No description provided for @memoryLongTermTitle.
  ///
  /// In en, this message translates to:
  /// **'Long-term Memory'**
  String get memoryLongTermTitle;

  /// No description provided for @memoryNoShortTerm.
  ///
  /// In en, this message translates to:
  /// **'No short-term memory yet'**
  String get memoryNoShortTerm;

  /// No description provided for @memoryNoShortTermDesc.
  ///
  /// In en, this message translates to:
  /// **'Process information from conversations settles into short-term memory and later gets organized into long-term memory.'**
  String get memoryNoShortTermDesc;

  /// No description provided for @memoryFilteredNoShortTerm.
  ///
  /// In en, this message translates to:
  /// **'No short-term memory under current filter'**
  String get memoryFilteredNoShortTerm;

  /// No description provided for @memoryFilteredNoShortTermDesc.
  ///
  /// In en, this message translates to:
  /// **'Check back later, new short-term memories will appear gradually.'**
  String get memoryFilteredNoShortTermDesc;

  /// No description provided for @memoryNoLongTerm.
  ///
  /// In en, this message translates to:
  /// **'Long-term memory not yet initialized'**
  String get memoryNoLongTerm;

  /// No description provided for @memoryNoLongTermDesc.
  ///
  /// In en, this message translates to:
  /// **'Once memory capability is enabled, your cross-session long-term memories will accumulate here.'**
  String get memoryNoLongTermDesc;

  /// No description provided for @memoryDeleteConfirmTitle.
  ///
  /// In en, this message translates to:
  /// **'Are you sure you want to delete?'**
  String get memoryDeleteConfirmTitle;

  /// No description provided for @memoryDeleteWarning.
  ///
  /// In en, this message translates to:
  /// **'This action cannot be undone'**
  String get memoryDeleteWarning;

  /// No description provided for @memoryEditDisabled.
  ///
  /// In en, this message translates to:
  /// **'Editing short-term memory is not supported'**
  String get memoryEditDisabled;

  /// No description provided for @memoryDeleteDisabled.
  ///
  /// In en, this message translates to:
  /// **'Deleting short-term memory is not supported'**
  String get memoryDeleteDisabled;

  /// No description provided for @memoryGreeting.
  ///
  /// In en, this message translates to:
  /// **'Hi there, We'll keep your memories together here.'**
  String get memoryGreeting;

  /// No description provided for @memorySelectedCount.
  ///
  /// In en, this message translates to:
  /// **'{n} selected'**
  String memorySelectedCount(Object n);

  /// No description provided for @memoryDeselectAll.
  ///
  /// In en, this message translates to:
  /// **'Deselect all'**
  String get memoryDeselectAll;

  /// No description provided for @memoryEditTitle.
  ///
  /// In en, this message translates to:
  /// **'Edit Memory'**
  String get memoryEditTitle;

  /// No description provided for @memoryIdLabel.
  ///
  /// In en, this message translates to:
  /// **'Memory ID'**
  String get memoryIdLabel;

  /// No description provided for @memoryMatchScore.
  ///
  /// In en, this message translates to:
  /// **'Match Score'**
  String get memoryMatchScore;

  /// No description provided for @memoryAdditionalInfo.
  ///
  /// In en, this message translates to:
  /// **'Additional Info'**
  String get memoryAdditionalInfo;

  /// No description provided for @memoryAddLongTerm.
  ///
  /// In en, this message translates to:
  /// **'Add Long-term Memory'**
  String get memoryAddLongTerm;

  /// No description provided for @memorySaveToLongTerm.
  ///
  /// In en, this message translates to:
  /// **'Save to Long-term Memory'**
  String get memorySaveToLongTerm;

  /// No description provided for @memoryLongTermAdded.
  ///
  /// In en, this message translates to:
  /// **'Long-term memory added'**
  String get memoryLongTermAdded;

  /// No description provided for @memoryEditLongTerm.
  ///
  /// In en, this message translates to:
  /// **'Edit Long-term Memory'**
  String get memoryEditLongTerm;

  /// No description provided for @memorySaveChanges.
  ///
  /// In en, this message translates to:
  /// **'Save changes'**
  String get memorySaveChanges;

  /// No description provided for @memoryDeleteLongTermConfirm.
  ///
  /// In en, this message translates to:
  /// **'Delete this long-term memory?'**
  String get memoryDeleteLongTermConfirm;

  /// No description provided for @memoryLongTermDeleted.
  ///
  /// In en, this message translates to:
  /// **'Long-term memory deleted'**
  String get memoryLongTermDeleted;

  /// No description provided for @memoryLongTermFailed.
  ///
  /// In en, this message translates to:
  /// **'Long-term memory operation failed: {error}'**
  String memoryLongTermFailed(Object error);

  /// No description provided for @memoryNoMemories.
  ///
  /// In en, this message translates to:
  /// **'No memories'**
  String get memoryNoMemories;

  /// No description provided for @memoryNoMemoriesDesc.
  ///
  /// In en, this message translates to:
  /// **'Start exploring and add content you like'**
  String get memoryNoMemoriesDesc;

  /// No description provided for @pluginMarketTitle.
  ///
  /// In en, this message translates to:
  /// **'Plugin Market'**
  String get pluginMarketTitle;

  /// No description provided for @pluginMarketEmpty.
  ///
  /// In en, this message translates to:
  /// **'No plugins available'**
  String get pluginMarketEmpty;

  /// No description provided for @pluginMarketEmptyDesc.
  ///
  /// In en, this message translates to:
  /// **'Official plugins will appear here once connected'**
  String get pluginMarketEmptyDesc;

  /// No description provided for @pluginInstall.
  ///
  /// In en, this message translates to:
  /// **'Install'**
  String get pluginInstall;

  /// No description provided for @pluginUpdate.
  ///
  /// In en, this message translates to:
  /// **'Update'**
  String get pluginUpdate;

  /// No description provided for @pluginUninstall.
  ///
  /// In en, this message translates to:
  /// **'Uninstall'**
  String get pluginUninstall;

  /// No description provided for @pluginCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get pluginCancel;

  /// No description provided for @pluginNoDescription.
  ///
  /// In en, this message translates to:
  /// **'No description'**
  String get pluginNoDescription;

  /// No description provided for @pluginIncompatible.
  ///
  /// In en, this message translates to:
  /// **'This plugin is incompatible with the current version'**
  String get pluginIncompatible;

  /// No description provided for @pluginLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load plugin market'**
  String get pluginLoadFailed;

  /// No description provided for @pluginInstallFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to install plugin'**
  String get pluginInstallFailed;

  /// No description provided for @pluginUpdateFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update plugin'**
  String get pluginUpdateFailed;

  /// No description provided for @pluginToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to toggle plugin'**
  String get pluginToggleFailed;

  /// No description provided for @pluginUninstallFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to uninstall plugin'**
  String get pluginUninstallFailed;

  /// No description provided for @pluginUninstallTitle.
  ///
  /// In en, this message translates to:
  /// **'Uninstall Plugin'**
  String get pluginUninstallTitle;

  /// No description provided for @pluginUninstallConfirmMsg.
  ///
  /// In en, this message translates to:
  /// **'Uninstall "{name}"?'**
  String pluginUninstallConfirmMsg(Object name);

  /// No description provided for @pluginInstalledMsg.
  ///
  /// In en, this message translates to:
  /// **'Installed {name}'**
  String pluginInstalledMsg(Object name);

  /// No description provided for @pluginUpdatedMsg.
  ///
  /// In en, this message translates to:
  /// **'Updated {name}'**
  String pluginUpdatedMsg(Object name);

  /// No description provided for @pluginEnabledMsg.
  ///
  /// In en, this message translates to:
  /// **'Enabled {name}'**
  String pluginEnabledMsg(Object name);

  /// No description provided for @pluginDisabledMsg.
  ///
  /// In en, this message translates to:
  /// **'Disabled {name}'**
  String pluginDisabledMsg(Object name);

  /// No description provided for @pluginUninstalledMsg.
  ///
  /// In en, this message translates to:
  /// **'Uninstalled {name}'**
  String pluginUninstalledMsg(Object name);

  /// No description provided for @pluginKindBundledModule.
  ///
  /// In en, this message translates to:
  /// **'Bundled module'**
  String get pluginKindBundledModule;

  /// No description provided for @pluginKindRuntimeBundle.
  ///
  /// In en, this message translates to:
  /// **'Runtime bundle'**
  String get pluginKindRuntimeBundle;

  /// No description provided for @pluginKindCompanionApp.
  ///
  /// In en, this message translates to:
  /// **'Companion app'**
  String get pluginKindCompanionApp;

  /// No description provided for @pluginDetailTitle.
  ///
  /// In en, this message translates to:
  /// **'Plugin Details'**
  String get pluginDetailTitle;

  /// No description provided for @pluginSearchHint.
  ///
  /// In en, this message translates to:
  /// **'Search plugins, descriptions, or capabilities'**
  String get pluginSearchHint;

  /// No description provided for @pluginSearchEmpty.
  ///
  /// In en, this message translates to:
  /// **'No matching plugins'**
  String get pluginSearchEmpty;

  /// No description provided for @pluginAboutTitle.
  ///
  /// In en, this message translates to:
  /// **'About'**
  String get pluginAboutTitle;

  /// No description provided for @pluginCapabilitiesTitle.
  ///
  /// In en, this message translates to:
  /// **'Capabilities'**
  String get pluginCapabilitiesTitle;

  /// No description provided for @pluginNoCapabilities.
  ///
  /// In en, this message translates to:
  /// **'This plugin declares no additional capabilities'**
  String get pluginNoCapabilities;

  /// No description provided for @pluginInformationTitle.
  ///
  /// In en, this message translates to:
  /// **'Information'**
  String get pluginInformationTitle;

  /// No description provided for @pluginPublisherLabel.
  ///
  /// In en, this message translates to:
  /// **'Developer'**
  String get pluginPublisherLabel;

  /// No description provided for @pluginVersionLabel.
  ///
  /// In en, this message translates to:
  /// **'Version'**
  String get pluginVersionLabel;

  /// No description provided for @pluginTypeLabel.
  ///
  /// In en, this message translates to:
  /// **'Type'**
  String get pluginTypeLabel;

  /// No description provided for @pluginDownloadSizeLabel.
  ///
  /// In en, this message translates to:
  /// **'Download size'**
  String get pluginDownloadSizeLabel;

  /// No description provided for @pluginInterfaceVersionLabel.
  ///
  /// In en, this message translates to:
  /// **'Interface version'**
  String get pluginInterfaceVersionLabel;

  /// No description provided for @pluginStatusInstalled.
  ///
  /// In en, this message translates to:
  /// **'Installed'**
  String get pluginStatusInstalled;

  /// No description provided for @pluginStatusEnabled.
  ///
  /// In en, this message translates to:
  /// **'Enabled'**
  String get pluginStatusEnabled;

  /// No description provided for @pluginStatusNotInstalled.
  ///
  /// In en, this message translates to:
  /// **'Not installed'**
  String get pluginStatusNotInstalled;

  /// No description provided for @pluginEnableTitle.
  ///
  /// In en, this message translates to:
  /// **'Enable plugin'**
  String get pluginEnableTitle;

  /// No description provided for @pluginEnableDescription.
  ///
  /// In en, this message translates to:
  /// **'Allow the Agent to use capabilities from this plugin'**
  String get pluginEnableDescription;

  /// No description provided for @pluginRetry.
  ///
  /// In en, this message translates to:
  /// **'Retry'**
  String get pluginRetry;

  /// No description provided for @skillStoreTitle.
  ///
  /// In en, this message translates to:
  /// **'Skill Store'**
  String get skillStoreTitle;

  /// No description provided for @skillBuiltin.
  ///
  /// In en, this message translates to:
  /// **'Built-in'**
  String get skillBuiltin;

  /// No description provided for @skillOfficial.
  ///
  /// In en, this message translates to:
  /// **'Official'**
  String get skillOfficial;

  /// No description provided for @skillUser.
  ///
  /// In en, this message translates to:
  /// **'User'**
  String get skillUser;

  /// No description provided for @skillInstalled.
  ///
  /// In en, this message translates to:
  /// **'Installed'**
  String get skillInstalled;

  /// No description provided for @skillNotInstalled.
  ///
  /// In en, this message translates to:
  /// **'Not installed'**
  String get skillNotInstalled;

  /// No description provided for @skillEnabled.
  ///
  /// In en, this message translates to:
  /// **'Enabled'**
  String get skillEnabled;

  /// No description provided for @skillDisabled.
  ///
  /// In en, this message translates to:
  /// **'Disabled'**
  String get skillDisabled;

  /// No description provided for @skillInstall.
  ///
  /// In en, this message translates to:
  /// **'Install'**
  String get skillInstall;

  /// No description provided for @skillDelete.
  ///
  /// In en, this message translates to:
  /// **'Delete'**
  String get skillDelete;

  /// No description provided for @skillEmpty.
  ///
  /// In en, this message translates to:
  /// **'No skills available'**
  String get skillEmpty;

  /// No description provided for @skillNoDescription.
  ///
  /// In en, this message translates to:
  /// **'No description'**
  String get skillNoDescription;

  /// No description provided for @skillBuiltinRemovedDesc.
  ///
  /// In en, this message translates to:
  /// **'This built-in skill has been removed from the workspace. You can reinstall it anytime.'**
  String get skillBuiltinRemovedDesc;

  /// No description provided for @skillDeleteTitle.
  ///
  /// In en, this message translates to:
  /// **'Delete Skill'**
  String get skillDeleteTitle;

  /// No description provided for @skillDeleteConfirmMsg.
  ///
  /// In en, this message translates to:
  /// **'Delete "{name}"?'**
  String skillDeleteConfirmMsg(Object name);

  /// No description provided for @skillDeleted.
  ///
  /// In en, this message translates to:
  /// **'Deleted'**
  String get skillDeleted;

  /// No description provided for @skillDeleteFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to delete'**
  String get skillDeleteFailed;

  /// No description provided for @skillInstalledMsg.
  ///
  /// In en, this message translates to:
  /// **'Installed {name}'**
  String skillInstalledMsg(Object name);

  /// No description provided for @skillInstallFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to install'**
  String get skillInstallFailed;

  /// No description provided for @skillEnabledMsg.
  ///
  /// In en, this message translates to:
  /// **'Enabled {name}'**
  String skillEnabledMsg(Object name);

  /// No description provided for @skillDisabledMsg.
  ///
  /// In en, this message translates to:
  /// **'Disabled {name}'**
  String skillDisabledMsg(Object name);

  /// No description provided for @skillToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to toggle'**
  String get skillToggleFailed;

  /// No description provided for @skillSyncOfficialTooltip.
  ///
  /// In en, this message translates to:
  /// **'Install/update official skills'**
  String get skillSyncOfficialTooltip;

  /// No description provided for @skillSyncOfficialSuccess.
  ///
  /// In en, this message translates to:
  /// **'Official skills synced ({count})'**
  String skillSyncOfficialSuccess(Object count);

  /// No description provided for @skillSyncOfficialFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to sync official skills'**
  String get skillSyncOfficialFailed;

  /// No description provided for @skillLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load skills'**
  String get skillLoadFailed;

  /// No description provided for @modelProviderConfigTitle.
  ///
  /// In en, this message translates to:
  /// **'Provider Configuration'**
  String get modelProviderConfigTitle;

  /// No description provided for @modelProviderConfigDesc.
  ///
  /// In en, this message translates to:
  /// **'Add, switch, and maintain model service provider names, addresses, and keys.'**
  String get modelProviderConfigDesc;

  /// No description provided for @modelProviderName.
  ///
  /// In en, this message translates to:
  /// **'Provider Name'**
  String get modelProviderName;

  /// No description provided for @modelProviderNameHint.
  ///
  /// In en, this message translates to:
  /// **'e.g., DeepSeek'**
  String get modelProviderNameHint;

  /// No description provided for @modelProviderBaseUrlHint.
  ///
  /// In en, this message translates to:
  /// **'Append # to disable auto-complete request path'**
  String get modelProviderBaseUrlHint;

  /// No description provided for @modelProviderApiKeyHint.
  ///
  /// In en, this message translates to:
  /// **'Requests will be made without authentication when API Key is not filled in.'**
  String get modelProviderApiKeyHint;

  /// No description provided for @modelListTitle.
  ///
  /// In en, this message translates to:
  /// **'Model List'**
  String get modelListTitle;

  /// No description provided for @modelListDesc.
  ///
  /// In en, this message translates to:
  /// **'Supports manually adding models or fetching the remote model list from the current Provider.'**
  String get modelListDesc;

  /// No description provided for @modelListCount.
  ///
  /// In en, this message translates to:
  /// **'{count} models in total'**
  String modelListCount(Object count);

  /// No description provided for @modelAddPrompt.
  ///
  /// In en, this message translates to:
  /// **'Please add a model!'**
  String get modelAddPrompt;

  /// No description provided for @modelBuiltinProvider.
  ///
  /// In en, this message translates to:
  /// **'Built-in Provider'**
  String get modelBuiltinProvider;

  /// No description provided for @modelIdEmpty.
  ///
  /// In en, this message translates to:
  /// **'Model ID cannot be empty and cannot start with 'scene.''**
  String get modelIdEmpty;

  /// No description provided for @modelAlreadyExists.
  ///
  /// In en, this message translates to:
  /// **'Model already exists'**
  String get modelAlreadyExists;

  /// No description provided for @modelAdded.
  ///
  /// In en, this message translates to:
  /// **'Model added'**
  String get modelAdded;

  /// No description provided for @modelDeleted.
  ///
  /// In en, this message translates to:
  /// **'Model deleted'**
  String get modelDeleted;

  /// No description provided for @modelDeleteFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to delete model'**
  String get modelDeleteFailed;

  /// No description provided for @modelIdHint.
  ///
  /// In en, this message translates to:
  /// **'Enter model ID'**
  String get modelIdHint;

  /// No description provided for @modelAddProviderTitle.
  ///
  /// In en, this message translates to:
  /// **'Add Provider'**
  String get modelAddProviderTitle;

  /// No description provided for @modelAddButton.
  ///
  /// In en, this message translates to:
  /// **'Add'**
  String get modelAddButton;

  /// No description provided for @modelProviderAdded.
  ///
  /// In en, this message translates to:
  /// **'Provider added'**
  String get modelProviderAdded;

  /// No description provided for @modelProviderAddFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to add Provider: {error}'**
  String modelProviderAddFailed(Object error);

  /// No description provided for @modelDeleteProviderTitle.
  ///
  /// In en, this message translates to:
  /// **'Delete Provider'**
  String get modelDeleteProviderTitle;

  /// No description provided for @modelDeleteProviderMsg.
  ///
  /// In en, this message translates to:
  /// **'Delete "{name}"? Scene bindings will be preserved, but you need to reselect an available Provider.'**
  String modelDeleteProviderMsg(Object name);

  /// No description provided for @modelProviderDeleted.
  ///
  /// In en, this message translates to:
  /// **'Provider deleted'**
  String get modelProviderDeleted;

  /// No description provided for @modelProviderDeleteFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to delete Provider: {error}'**
  String modelProviderDeleteFailed(Object error);

  /// No description provided for @modelProviderLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load model provider settings'**
  String get modelProviderLoadFailed;

  /// No description provided for @modelProviderSwitchFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to switch providers: {error}'**
  String modelProviderSwitchFailed(Object error);

  /// No description provided for @modelProviderBaseUrlRequired.
  ///
  /// In en, this message translates to:
  /// **'Enter a Base URL first'**
  String get modelProviderBaseUrlRequired;

  /// No description provided for @modelProviderInvalidBaseUrl.
  ///
  /// In en, this message translates to:
  /// **'Enter a valid http(s) Base URL'**
  String get modelProviderInvalidBaseUrl;

  /// No description provided for @modelProviderFetchedModels.
  ///
  /// In en, this message translates to:
  /// **'Fetched {count} models'**
  String modelProviderFetchedModels(Object count);

  /// No description provided for @modelProviderFetchFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to fetch the model list: {error}'**
  String modelProviderFetchFailed(Object error);

  /// No description provided for @sceneModelMapping.
  ///
  /// In en, this message translates to:
  /// **'Scene Mapping'**
  String get sceneModelMapping;

  /// No description provided for @sceneModelMappingDesc.
  ///
  /// In en, this message translates to:
  /// **'Bind Providers and models by scene. Unbound scenes will continue using the default model.'**
  String get sceneModelMappingDesc;

  /// No description provided for @sceneModelRefreshList.
  ///
  /// In en, this message translates to:
  /// **'Refresh model list'**
  String get sceneModelRefreshList;

  /// No description provided for @sceneModelSearchHint.
  ///
  /// In en, this message translates to:
  /// **'Click the button on the right to search, collapse, and select models by Provider; the top search bar stays fixed.'**
  String get sceneModelSearchHint;

  /// No description provided for @sceneModelNoScenes.
  ///
  /// In en, this message translates to:
  /// **'No configurable scenes'**
  String get sceneModelNoScenes;

  /// No description provided for @sceneModelLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load scene model settings'**
  String get sceneModelLoadFailed;

  /// No description provided for @sceneModelPartialUpdateFailed.
  ///
  /// In en, this message translates to:
  /// **'Updated some models, but these providers failed: {profiles}'**
  String sceneModelPartialUpdateFailed(Object profiles);

  /// No description provided for @sceneModelUpdatedModels.
  ///
  /// In en, this message translates to:
  /// **'Updated {count} models'**
  String sceneModelUpdatedModels(Object count);

  /// No description provided for @sceneModelRefreshFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to refresh the model list: {error}'**
  String sceneModelRefreshFailed(Object error);

  /// No description provided for @sceneModelInvalidModelId.
  ///
  /// In en, this message translates to:
  /// **'Model ID can't start with scene.'**
  String get sceneModelInvalidModelId;

  /// No description provided for @sceneModelBoundToast.
  ///
  /// In en, this message translates to:
  /// **'{scene} is now using {model}'**
  String sceneModelBoundToast(Object scene, Object model);

  /// No description provided for @sceneModelSaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save {scene}: {error}'**
  String sceneModelSaveFailed(Object scene, Object error);

  /// No description provided for @sceneModelBindingCleared.
  ///
  /// In en, this message translates to:
  /// **'Cleared the binding for {scene}'**
  String sceneModelBindingCleared(Object scene);

  /// No description provided for @sceneModelDefaultRestored.
  ///
  /// In en, this message translates to:
  /// **'{scene} is back to the default model'**
  String sceneModelDefaultRestored(Object scene);

  /// No description provided for @sceneModelClearFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to clear {scene}: {error}'**
  String sceneModelClearFailed(Object scene, Object error);

  /// No description provided for @modelsNoAvailableModels.
  ///
  /// In en, this message translates to:
  /// **'No models available'**
  String get modelsNoAvailableModels;

  /// No description provided for @alarmSaved.
  ///
  /// In en, this message translates to:
  /// **'Alarm settings saved'**
  String get alarmSaved;

  /// No description provided for @alarmRingtoneSource.
  ///
  /// In en, this message translates to:
  /// **'Ringtone Source'**
  String get alarmRingtoneSource;

  /// No description provided for @alarmSystemDefault.
  ///
  /// In en, this message translates to:
  /// **'System Default'**
  String get alarmSystemDefault;

  /// No description provided for @alarmSystemDefaultDesc.
  ///
  /// In en, this message translates to:
  /// **'No extra configuration needed, best compatibility'**
  String get alarmSystemDefaultDesc;

  /// No description provided for @alarmLocalMp3.
  ///
  /// In en, this message translates to:
  /// **'Local MP3'**
  String get alarmLocalMp3;

  /// No description provided for @alarmLocalMp3Desc.
  ///
  /// In en, this message translates to:
  /// **'Select an MP3 file on your phone as the alarm ringtone'**
  String get alarmLocalMp3Desc;

  /// No description provided for @alarmMp3Url.
  ///
  /// In en, this message translates to:
  /// **'MP3 URL'**
  String get alarmMp3Url;

  /// No description provided for @alarmMp3UrlDesc.
  ///
  /// In en, this message translates to:
  /// **'Use an HTTP(S) URL to play an online MP3'**
  String get alarmMp3UrlDesc;

  /// No description provided for @alarmAudioPermissionDenied.
  ///
  /// In en, this message translates to:
  /// **'Audio read permission not granted'**
  String get alarmAudioPermissionDenied;

  /// No description provided for @alarmInvalidFilePath.
  ///
  /// In en, this message translates to:
  /// **'Invalid file path, please select again'**
  String get alarmInvalidFilePath;

  /// No description provided for @alarmSelectLocalFirst.
  ///
  /// In en, this message translates to:
  /// **'Please select a local MP3 file first'**
  String get alarmSelectLocalFirst;

  /// No description provided for @alarmEnterHttpsUrl.
  ///
  /// In en, this message translates to:
  /// **'Please enter an HTTP(S) MP3 URL'**
  String get alarmEnterHttpsUrl;

  /// No description provided for @alarmLocalFile.
  ///
  /// In en, this message translates to:
  /// **'Local File'**
  String get alarmLocalFile;

  /// No description provided for @alarmSelectMp3.
  ///
  /// In en, this message translates to:
  /// **'Select MP3 File'**
  String get alarmSelectMp3;

  /// No description provided for @authorizePageTitle.
  ///
  /// In en, this message translates to:
  /// **'App Permission Authorization'**
  String get authorizePageTitle;

  /// No description provided for @authorizeReceiveNotifications.
  ///
  /// In en, this message translates to:
  /// **'Receive message notifications'**
  String get authorizeReceiveNotifications;

  /// No description provided for @authorizeNotificationsDesc.
  ///
  /// In en, this message translates to:
  /// **'Enable this to get task progress updates in time'**
  String get authorizeNotificationsDesc;

  /// No description provided for @storageUsageTitle.
  ///
  /// In en, this message translates to:
  /// **'Storage Usage'**
  String get storageUsageTitle;

  /// No description provided for @storageUsageSubtitle.
  ///
  /// In en, this message translates to:
  /// **'View storage usage details and clean up by category'**
  String get storageUsageSubtitle;

  /// No description provided for @storageAnalyzeFailed.
  ///
  /// In en, this message translates to:
  /// **'Storage analysis failed, please try again'**
  String get storageAnalyzeFailed;

  /// No description provided for @storageCategoryCleaned.
  ///
  /// In en, this message translates to:
  /// **'Cleaned {name}, freed {size}'**
  String storageCategoryCleaned(Object name, Object size);

  /// No description provided for @storageCleanFailed.
  ///
  /// In en, this message translates to:
  /// **'Cleanup failed, please try again later'**
  String get storageCleanFailed;

  /// No description provided for @storageCleanCategory.
  ///
  /// In en, this message translates to:
  /// **'Clean {name}'**
  String storageCleanCategory(Object name);

  /// No description provided for @storageCleanConfirmMsg.
  ///
  /// In en, this message translates to:
  /// **'Confirm cleanup of this category?'**
  String get storageCleanConfirmMsg;

  /// No description provided for @storageCleanScope.
  ///
  /// In en, this message translates to:
  /// **'Cleanup Scope'**
  String get storageCleanScope;

  /// No description provided for @storageCleanAll.
  ///
  /// In en, this message translates to:
  /// **'All'**
  String get storageCleanAll;

  /// No description provided for @storageClean7Days.
  ///
  /// In en, this message translates to:
  /// **'7 days ago'**
  String get storageClean7Days;

  /// No description provided for @storageClean30Days.
  ///
  /// In en, this message translates to:
  /// **'30 days ago'**
  String get storageClean30Days;

  /// No description provided for @storageStrategyName.
  ///
  /// In en, this message translates to:
  /// **'Strategy: {name}'**
  String storageStrategyName(Object name);

  /// No description provided for @storageStrategyDone.
  ///
  /// In en, this message translates to:
  /// **'Strategy completed, freed {size}'**
  String storageStrategyDone(Object size);

  /// No description provided for @storageStrategyPartialDone.
  ///
  /// In en, this message translates to:
  /// **'Strategy completed, freed {size}, {count} items not fully successful'**
  String storageStrategyPartialDone(Object count, Object size);

  /// No description provided for @storageStrategyFailed.
  ///
  /// In en, this message translates to:
  /// **'Strategy failed, please try again later'**
  String get storageStrategyFailed;

  /// No description provided for @storageLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load'**
  String get storageLoadFailed;

  /// No description provided for @storageReanalyze.
  ///
  /// In en, this message translates to:
  /// **'Reanalyze'**
  String get storageReanalyze;

  /// No description provided for @storageTotalUsage.
  ///
  /// In en, this message translates to:
  /// **'Total Usage'**
  String get storageTotalUsage;

  /// No description provided for @storageAppSize.
  ///
  /// In en, this message translates to:
  /// **'App Size'**
  String get storageAppSize;

  /// No description provided for @storageUserData.
  ///
  /// In en, this message translates to:
  /// **'User Data'**
  String get storageUserData;

  /// No description provided for @storageCleanable.
  ///
  /// In en, this message translates to:
  /// **'Cleanable'**
  String get storageCleanable;

  /// No description provided for @storageStatsSource.
  ///
  /// In en, this message translates to:
  /// **'Statistics source: {source}'**
  String storageStatsSource(Object source);

  /// No description provided for @storagePackageName.
  ///
  /// In en, this message translates to:
  /// **'Current package: {name}'**
  String storagePackageName(Object name);

  /// No description provided for @storageTrendFirst.
  ///
  /// In en, this message translates to:
  /// **'This is the first analysis. Usage trends will be shown in future analyses.'**
  String get storageTrendFirst;

  /// No description provided for @storageSmartCleanup.
  ///
  /// In en, this message translates to:
  /// **'Smart Cleanup'**
  String get storageSmartCleanup;

  /// No description provided for @storageExecute.
  ///
  /// In en, this message translates to:
  /// **'Execute'**
  String get storageExecute;

  /// No description provided for @storageUsageAnalysis.
  ///
  /// In en, this message translates to:
  /// **'Usage Analysis'**
  String get storageUsageAnalysis;

  /// No description provided for @storageClean.
  ///
  /// In en, this message translates to:
  /// **'Clean'**
  String get storageClean;

  /// No description provided for @storageRiskLow.
  ///
  /// In en, this message translates to:
  /// **'Low Risk'**
  String get storageRiskLow;

  /// No description provided for @storageRiskCaution.
  ///
  /// In en, this message translates to:
  /// **'Caution'**
  String get storageRiskCaution;

  /// No description provided for @storageRiskHigh.
  ///
  /// In en, this message translates to:
  /// **'High Risk'**
  String get storageRiskHigh;

  /// No description provided for @storageReadOnly.
  ///
  /// In en, this message translates to:
  /// **'Read Only'**
  String get storageReadOnly;

  /// No description provided for @storageSystemStats.
  ///
  /// In en, this message translates to:
  /// **'System statistics (closer to system settings)'**
  String get storageSystemStats;

  /// No description provided for @storageDirectoryScan.
  ///
  /// In en, this message translates to:
  /// **'Directory scan estimate'**
  String get storageDirectoryScan;

  /// No description provided for @storageAdditionalInfo.
  ///
  /// In en, this message translates to:
  /// **'Additional Info'**
  String get storageAdditionalInfo;

  /// No description provided for @storageCatAppBinary.
  ///
  /// In en, this message translates to:
  /// **'App Binary'**
  String get storageCatAppBinary;

  /// No description provided for @storageCatAppBinaryDesc.
  ///
  /// In en, this message translates to:
  /// **'Installed app files (APK/AAB split)'**
  String get storageCatAppBinaryDesc;

  /// No description provided for @storageCatCache.
  ///
  /// In en, this message translates to:
  /// **'Cache'**
  String get storageCatCache;

  /// No description provided for @storageCatCacheDesc.
  ///
  /// In en, this message translates to:
  /// **'Temporary files and image cache, safe to clean'**
  String get storageCatCacheDesc;

  /// No description provided for @storageCatCacheHint.
  ///
  /// In en, this message translates to:
  /// **'Will regenerate automatically during use after cleanup'**
  String get storageCatCacheHint;

  /// No description provided for @storageCatConversation.
  ///
  /// In en, this message translates to:
  /// **'Conversation History'**
  String get storageCatConversation;

  /// No description provided for @storageCatConversationDesc.
  ///
  /// In en, this message translates to:
  /// **'Chat and tool execution history (estimated)'**
  String get storageCatConversationDesc;

  /// No description provided for @storageCatConversationHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete historical message records and cannot be recovered'**
  String get storageCatConversationHint;

  /// No description provided for @storageCatDatabaseOther.
  ///
  /// In en, this message translates to:
  /// **'Other Database'**
  String get storageCatDatabaseOther;

  /// No description provided for @storageCatDatabaseOtherDesc.
  ///
  /// In en, this message translates to:
  /// **'Indexes and system tables'**
  String get storageCatDatabaseOtherDesc;

  /// No description provided for @storageCatWorkspaceBrowser.
  ///
  /// In en, this message translates to:
  /// **'Workspace Browser Artifacts'**
  String get storageCatWorkspaceBrowser;

  /// No description provided for @storageCatWorkspaceBrowserDesc.
  ///
  /// In en, this message translates to:
  /// **'Browser screenshots, downloads, and intermediate files'**
  String get storageCatWorkspaceBrowserDesc;

  /// No description provided for @storageCatWorkspaceBrowserHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete browser tool intermediate files'**
  String get storageCatWorkspaceBrowserHint;

  /// No description provided for @storageCatWorkspaceOffloads.
  ///
  /// In en, this message translates to:
  /// **'Workspace Offloads'**
  String get storageCatWorkspaceOffloads;

  /// No description provided for @storageCatWorkspaceOffloadsDesc.
  ///
  /// In en, this message translates to:
  /// **'Tool offline outputs and temporary files'**
  String get storageCatWorkspaceOffloadsDesc;

  /// No description provided for @storageCatWorkspaceOffloadsHint.
  ///
  /// In en, this message translates to:
  /// **'Only deletes offline artifacts, does not affect core functionality'**
  String get storageCatWorkspaceOffloadsHint;

  /// No description provided for @storageCatWorkspaceAttachments.
  ///
  /// In en, this message translates to:
  /// **'Workspace Attachments'**
  String get storageCatWorkspaceAttachments;

  /// No description provided for @storageCatWorkspaceAttachmentsDesc.
  ///
  /// In en, this message translates to:
  /// **'Attachment files used by historical tasks'**
  String get storageCatWorkspaceAttachmentsDesc;

  /// No description provided for @storageCatWorkspaceAttachmentsHint.
  ///
  /// In en, this message translates to:
  /// **'May affect viewing attachments in historical tasks'**
  String get storageCatWorkspaceAttachmentsHint;

  /// No description provided for @storageCatWorkspaceShared.
  ///
  /// In en, this message translates to:
  /// **'Workspace Shared'**
  String get storageCatWorkspaceShared;

  /// No description provided for @storageCatWorkspaceSharedDesc.
  ///
  /// In en, this message translates to:
  /// **'Shared workspace files across tasks'**
  String get storageCatWorkspaceSharedDesc;

  /// No description provided for @storageCatWorkspaceSharedHint.
  ///
  /// In en, this message translates to:
  /// **'May affect subsequent tasks reusing shared files'**
  String get storageCatWorkspaceSharedHint;

  /// No description provided for @storageCatWorkspaceMemory.
  ///
  /// In en, this message translates to:
  /// **'Workspace Memory Data'**
  String get storageCatWorkspaceMemory;

  /// No description provided for @storageCatWorkspaceMemoryDesc.
  ///
  /// In en, this message translates to:
  /// **'Long/short-term memory and index data'**
  String get storageCatWorkspaceMemoryDesc;

  /// No description provided for @storageCatWorkspaceUserFiles.
  ///
  /// In en, this message translates to:
  /// **'Workspace User Files'**
  String get storageCatWorkspaceUserFiles;

  /// No description provided for @storageCatWorkspaceUserFilesDesc.
  ///
  /// In en, this message translates to:
  /// **'Files manually saved to workspace by user'**
  String get storageCatWorkspaceUserFilesDesc;

  /// No description provided for @storageCatTerminalLocal.
  ///
  /// In en, this message translates to:
  /// **'Terminal Runtime (local)'**
  String get storageCatTerminalLocal;

  /// No description provided for @storageCatTerminalLocalDesc.
  ///
  /// In en, this message translates to:
  /// **'Alpine/Ubuntu terminal local runtime directory'**
  String get storageCatTerminalLocalDesc;

  /// No description provided for @storageCatTerminalLocalHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete terminal local directory, needs re-initialization'**
  String get storageCatTerminalLocalHint;

  /// No description provided for @storageCatTerminalBootstrap.
  ///
  /// In en, this message translates to:
  /// **'Terminal Runtime (bootstrap)'**
  String get storageCatTerminalBootstrap;

  /// No description provided for @storageCatTerminalBootstrapDesc.
  ///
  /// In en, this message translates to:
  /// **'proot/lib/rootfs bootstrap files'**
  String get storageCatTerminalBootstrapDesc;

  /// No description provided for @storageCatTerminalBootstrapHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete terminal bootstrap files, needs re-initialization'**
  String get storageCatTerminalBootstrapHint;

  /// No description provided for @storageCatSharedDrafts.
  ///
  /// In en, this message translates to:
  /// **'Shared Drafts'**
  String get storageCatSharedDrafts;

  /// No description provided for @storageCatSharedDraftsDesc.
  ///
  /// In en, this message translates to:
  /// **'Draft cache from external sharing imports'**
  String get storageCatSharedDraftsDesc;

  /// No description provided for @storageCatSharedDraftsHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete unsent draft attachments'**
  String get storageCatSharedDraftsHint;

  /// No description provided for @storageCatMcpInbox.
  ///
  /// In en, this message translates to:
  /// **'MCP Inbox'**
  String get storageCatMcpInbox;

  /// No description provided for @storageCatMcpInboxDesc.
  ///
  /// In en, this message translates to:
  /// **'MCP file transfer receive directory'**
  String get storageCatMcpInboxDesc;

  /// No description provided for @storageCatMcpInboxHint.
  ///
  /// In en, this message translates to:
  /// **'Will delete files in MCP inbox'**
  String get storageCatMcpInboxHint;

  /// No description provided for @storageCatLegacyWorkspace.
  ///
  /// In en, this message translates to:
  /// **'Legacy Data'**
  String get storageCatLegacyWorkspace;

  /// No description provided for @storageCatLegacyWorkspaceDesc.
  ///
  /// In en, this message translates to:
  /// **'Old workspace directories possibly left after upgrade'**
  String get storageCatLegacyWorkspaceDesc;

  /// No description provided for @storageCatLegacyWorkspaceHint.
  ///
  /// In en, this message translates to:
  /// **'Confirm it is no longer needed before cleanup'**
  String get storageCatLegacyWorkspaceHint;

  /// No description provided for @storageCatOtherUserData.
  ///
  /// In en, this message translates to:
  /// **'Other Data'**
  String get storageCatOtherUserData;

  /// No description provided for @storageCatOtherUserDataDesc.
  ///
  /// In en, this message translates to:
  /// **'Data not matched to any category rule'**
  String get storageCatOtherUserDataDesc;

  /// No description provided for @storageStrategySafeQuick.
  ///
  /// In en, this message translates to:
  /// **'Safe Quick Cleanup'**
  String get storageStrategySafeQuick;

  /// No description provided for @storageStrategySafeQuickDesc.
  ///
  /// In en, this message translates to:
  /// **'Prioritize cleaning low-risk cache and temporary artifacts'**
  String get storageStrategySafeQuickDesc;

  /// No description provided for @storageStrategyBalanceDeep.
  ///
  /// In en, this message translates to:
  /// **'Balanced Deep Cleanup'**
  String get storageStrategyBalanceDeep;

  /// No description provided for @storageStrategyBalanceDeepDesc.
  ///
  /// In en, this message translates to:
  /// **'Free more space while keeping core user data and files'**
  String get storageStrategyBalanceDeepDesc;

  /// No description provided for @storageStrategyFree1gb.
  ///
  /// In en, this message translates to:
  /// **'Target Free 1GB'**
  String get storageStrategyFree1gb;

  /// No description provided for @storageStrategyFree1gbDesc.
  ///
  /// In en, this message translates to:
  /// **'Clean in high-value order, aiming for 1GB release target'**
  String get storageStrategyFree1gbDesc;

  /// No description provided for @storageHintConversation.
  ///
  /// In en, this message translates to:
  /// **'If history is not released, re-enter the page and run "Reanalyze"'**
  String get storageHintConversation;

  /// No description provided for @storageHintTerminal.
  ///
  /// In en, this message translates to:
  /// **'After terminal runtime is cleaned, you can re-initialize it from the Terminal Environment page'**
  String get storageHintTerminal;

  /// No description provided for @storageHintGeneral.
  ///
  /// In en, this message translates to:
  /// **'If cleanup fails, try again later or restart the app'**
  String get storageHintGeneral;

  /// No description provided for @storageHintNotCleanable.
  ///
  /// In en, this message translates to:
  /// **'This category is currently not cleanable'**
  String get storageHintNotCleanable;

  /// No description provided for @storageHintSkipped.
  ///
  /// In en, this message translates to:
  /// **'This category was skipped (optional)'**
  String get storageHintSkipped;

  /// No description provided for @storageCleanPartialFailed.
  ///
  /// In en, this message translates to:
  /// **'Some cleanup failed: {hint}'**
  String storageCleanPartialFailed(Object hint);

  /// No description provided for @storageCleanPartialFailedGeneric.
  ///
  /// In en, this message translates to:
  /// **'Some files failed to clean up, please try again later'**
  String get storageCleanPartialFailedGeneric;

  /// No description provided for @storageTrendVsLast.
  ///
  /// In en, this message translates to:
  /// **'Vs last analysis: total {total}, cleanable {cleanable}'**
  String storageTrendVsLast(Object cleanable, Object total);

  /// No description provided for @storageLastAnalyzed.
  ///
  /// In en, this message translates to:
  /// **'Last analyzed: {time}'**
  String storageLastAnalyzed(Object time);

  /// No description provided for @aboutDescription.
  ///
  /// In en, this message translates to:
  /// **'ClawBot is an AI assistant app centered on intelligent conversation, using semantic understanding and continuous learning to help with information processing, decision support, and daily management.'**
  String get aboutDescription;

  /// No description provided for @aboutBetaProgramTitle.
  ///
  /// In en, this message translates to:
  /// **'Join beta testing'**
  String get aboutBetaProgramTitle;

  /// No description provided for @aboutBetaProgramDescription.
  ///
  /// In en, this message translates to:
  /// **'Get faster four-part beta updates.'**
  String get aboutBetaProgramDescription;

  /// No description provided for @aboutBetaProgramToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update beta testing preference'**
  String get aboutBetaProgramToggleFailed;

  /// No description provided for @aboutPreferencesSectionTitle.
  ///
  /// In en, this message translates to:
  /// **'Update & Testing'**
  String get aboutPreferencesSectionTitle;

  /// No description provided for @aboutApkSourceTitle.
  ///
  /// In en, this message translates to:
  /// **'APK Download Source'**
  String get aboutApkSourceTitle;

  /// No description provided for @aboutApkSourceDescription.
  ///
  /// In en, this message translates to:
  /// **'Choose the source used for update installs.'**
  String get aboutApkSourceDescription;

  /// No description provided for @aboutApkSourceDisclaimer.
  ///
  /// In en, this message translates to:
  /// **'By using this app, you agree to our Privacy Policy and consent to the collection of anonymous usage information through the open-source website backend to help improve the software. You are solely responsible for any loss or consequence arising from your use of the app.'**
  String get aboutApkSourceDisclaimer;

  /// No description provided for @aboutApkSourceOptionCnb.
  ///
  /// In en, this message translates to:
  /// **'ClawBot website'**
  String get aboutApkSourceOptionCnb;

  /// No description provided for @aboutApkSourceOptionCnbDescription.
  ///
  /// In en, this message translates to:
  /// **'Served by the ClawBot website'**
  String get aboutApkSourceOptionCnbDescription;

  /// No description provided for @aboutApkSourceOptionGithub.
  ///
  /// In en, this message translates to:
  /// **'GitHub'**
  String get aboutApkSourceOptionGithub;

  /// No description provided for @aboutApkSourceOptionGithubDescription.
  ///
  /// In en, this message translates to:
  /// **'Official release source'**
  String get aboutApkSourceOptionGithubDescription;

  /// No description provided for @aboutApkSourceSwitchFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to switch APK download source'**
  String get aboutApkSourceSwitchFailed;

  /// No description provided for @aboutUpdateHintDefault.
  ///
  /// In en, this message translates to:
  /// **'Check for updates to get the latest version'**
  String get aboutUpdateHintDefault;

  /// No description provided for @workspaceMemoryLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load workspace memory config'**
  String get workspaceMemoryLoadFailed;

  /// No description provided for @agentSoulSaved.
  ///
  /// In en, this message translates to:
  /// **'Agent soul setting saved'**
  String get agentSoulSaved;

  /// No description provided for @agentSoulSaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save Agent soul setting'**
  String get agentSoulSaveFailed;

  /// No description provided for @chatPromptSaved.
  ///
  /// In en, this message translates to:
  /// **'Chat-only system prompt saved'**
  String get chatPromptSaved;

  /// No description provided for @chatPromptSaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save chat-only system prompt'**
  String get chatPromptSaveFailed;

  /// No description provided for @workspaceMemorySaved.
  ///
  /// In en, this message translates to:
  /// **'MEMORY.md saved'**
  String get workspaceMemorySaved;

  /// No description provided for @workspaceMemorySaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save MEMORY.md'**
  String get workspaceMemorySaveFailed;

  /// No description provided for @workspaceEmbeddingToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update memory embedding toggle'**
  String get workspaceEmbeddingToggleFailed;

  /// No description provided for @workspaceRollupToggleFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update nightly rollup toggle'**
  String get workspaceRollupToggleFailed;

  /// No description provided for @workspaceRollupDone.
  ///
  /// In en, this message translates to:
  /// **'Rollup completed'**
  String get workspaceRollupDone;

  /// No description provided for @workspaceRollupFailed.
  ///
  /// In en, this message translates to:
  /// **'Rollup failed'**
  String get workspaceRollupFailed;

  /// No description provided for @workspaceNone.
  ///
  /// In en, this message translates to:
  /// **'None'**
  String get workspaceNone;

  /// No description provided for @workspaceMemoryTitle.
  ///
  /// In en, this message translates to:
  /// **'Workspace Memory'**
  String get workspaceMemoryTitle;

  /// No description provided for @workspaceMemoryCapability.
  ///
  /// In en, this message translates to:
  /// **'Memory Capability'**
  String get workspaceMemoryCapability;

  /// No description provided for @workspaceEmbeddingReady.
  ///
  /// In en, this message translates to:
  /// **'Configured, vector retrieval available'**
  String get workspaceEmbeddingReady;

  /// No description provided for @workspaceEmbeddingNotReady.
  ///
  /// In en, this message translates to:
  /// **'Not configured, will fall back to lexical retrieval'**
  String get workspaceEmbeddingNotReady;

  /// No description provided for @workspaceGoToConfig.
  ///
  /// In en, this message translates to:
  /// **'Go to scene model config to set up embedding model'**
  String get workspaceGoToConfig;

  /// No description provided for @workspaceNightlyRollup.
  ///
  /// In en, this message translates to:
  /// **'Nightly Memory Rollup (22:00)'**
  String get workspaceNightlyRollup;

  /// No description provided for @workspaceLastRun.
  ///
  /// In en, this message translates to:
  /// **'Last run: {time}'**
  String workspaceLastRun(Object time);

  /// No description provided for @workspaceNextRun.
  ///
  /// In en, this message translates to:
  /// **'Next run: {time}'**
  String workspaceNextRun(Object time);

  /// No description provided for @workspaceRollupNow.
  ///
  /// In en, this message translates to:
  /// **'Rollup now'**
  String get workspaceRollupNow;

  /// No description provided for @workspaceSettingsAndMemory.
  ///
  /// In en, this message translates to:
  /// **'Agent Settings and Memory'**
  String get workspaceSettingsAndMemory;

  /// No description provided for @agentSoulSetting.
  ///
  /// In en, this message translates to:
  /// **'Agent Soul'**
  String get agentSoulSetting;

  /// No description provided for @chatPromptSetting.
  ///
  /// In en, this message translates to:
  /// **'Chat-only system prompt'**
  String get chatPromptSetting;

  /// No description provided for @workspaceMemoryMd.
  ///
  /// In en, this message translates to:
  /// **'MEMORY.md (Long-term Memory)'**
  String get workspaceMemoryMd;

  /// No description provided for @alpineNodeJs.
  ///
  /// In en, this message translates to:
  /// **'Node.js Runtime'**
  String get alpineNodeJs;

  /// No description provided for @alpineNpm.
  ///
  /// In en, this message translates to:
  /// **'Node.js Package Manager'**
  String get alpineNpm;

  /// No description provided for @alpineGit.
  ///
  /// In en, this message translates to:
  /// **'Git Version Control'**
  String get alpineGit;

  /// No description provided for @alpinePython.
  ///
  /// In en, this message translates to:
  /// **'Python Interpreter'**
  String get alpinePython;

  /// No description provided for @alpinePip.
  ///
  /// In en, this message translates to:
  /// **'Python Projects & Packages'**
  String get alpinePip;

  /// No description provided for @alpinePipInstall.
  ///
  /// In en, this message translates to:
  /// **'Python Package Installer'**
  String get alpinePipInstall;

  /// No description provided for @alpineCodex.
  ///
  /// In en, this message translates to:
  /// **'OpenAI Codex CLI for ACP Agents'**
  String get alpineCodex;

  /// No description provided for @alpineClaudeCode.
  ///
  /// In en, this message translates to:
  /// **'Anthropic Claude Code CLI for ACP Agents'**
  String get alpineClaudeCode;

  /// No description provided for @alpineOpenCode.
  ///
  /// In en, this message translates to:
  /// **'OpenCode CLI with built-in ACP support'**
  String get alpineOpenCode;

  /// No description provided for @alpineKimiCode.
  ///
  /// In en, this message translates to:
  /// **'Kimi Code official CLI and local Web UI'**
  String get alpineKimiCode;

  /// No description provided for @alpinePi.
  ///
  /// In en, this message translates to:
  /// **'Pi Agent with MCP tool support'**
  String get alpinePi;

  /// No description provided for @alpineSshClient.
  ///
  /// In en, this message translates to:
  /// **'SSH Client'**
  String get alpineSshClient;

  /// No description provided for @alpineSshpass.
  ///
  /// In en, this message translates to:
  /// **'SSH Password Helper'**
  String get alpineSshpass;

  /// No description provided for @alpineOpenSshServer.
  ///
  /// In en, this message translates to:
  /// **'OpenSSH Server'**
  String get alpineOpenSshServer;

  /// No description provided for @alpineDetectFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to detect terminal environment'**
  String get alpineDetectFailed;

  /// No description provided for @alpineBootTasksLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to load boot tasks'**
  String get alpineBootTasksLoadFailed;

  /// No description provided for @alpineConfigOpenFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to open terminal environment config'**
  String get alpineConfigOpenFailed;

  /// No description provided for @alpineBootTaskAdded.
  ///
  /// In en, this message translates to:
  /// **'Boot task added'**
  String get alpineBootTaskAdded;

  /// No description provided for @alpineBootTaskUpdated.
  ///
  /// In en, this message translates to:
  /// **'Boot task updated'**
  String get alpineBootTaskUpdated;

  /// No description provided for @alpineBootTaskSaveFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to save boot task'**
  String get alpineBootTaskSaveFailed;

  /// No description provided for @alpineBootEnabled.
  ///
  /// In en, this message translates to:
  /// **'Enabled auto-start on app launch'**
  String get alpineBootEnabled;

  /// No description provided for @alpineBootDisabled.
  ///
  /// In en, this message translates to:
  /// **'Disabled auto-start'**
  String get alpineBootDisabled;

  /// No description provided for @alpineBootTaskUpdateFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to update task'**
  String get alpineBootTaskUpdateFailed;

  /// No description provided for @alpineDeleteBootTask.
  ///
  /// In en, this message translates to:
  /// **'Delete Boot Task'**
  String get alpineDeleteBootTask;

  /// No description provided for @alpineDeleteBootTaskMsg.
  ///
  /// In en, this message translates to:
  /// **'Delete "{name}"?'**
  String alpineDeleteBootTaskMsg(Object name);

  /// No description provided for @alpineBootTaskDeleted.
  ///
  /// In en, this message translates to:
  /// **'Boot task deleted'**
  String get alpineBootTaskDeleted;

  /// No description provided for @alpineBootTaskDeleteFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to delete task'**
  String get alpineBootTaskDeleteFailed;

  /// No description provided for @alpineCommandSent.
  ///
  /// In en, this message translates to:
  /// **'Start command sent'**
  String get alpineCommandSent;

  /// No description provided for @alpineStartFailed.
  ///
  /// In en, this message translates to:
  /// **'Failed to start task'**
  String get alpineStartFailed;

  /// No description provided for @alpineDetecting.
  ///
  /// In en, this message translates to:
  /// **'Detecting environment'**
  String get alpineDetecting;

  /// No description provided for @alpineStartConfig.
  ///
  /// In en, this message translates to:
  /// **'Start configuration ({count} items)'**
  String alpineStartConfig(Object count);

  /// No description provided for @alpineAllReady.
  ///
  /// In en, this message translates to:
  /// **'All ready'**
  String get alpineAllReady;

  /// No description provided for @alpineDetectingDesc.
  ///
  /// In en, this message translates to:
  /// **'Detecting version info of common development tools in the selected terminal system.'**
  String get alpineDetectingDesc;

  /// No description provided for @alpineReadyCount.
  ///
  /// In en, this message translates to:
  /// **'{ready}/{total} items ready in the selected terminal system. Check missing items and auto-configure in ReTerminal.'**
  String alpineReadyCount(Object ready, Object total);

  /// No description provided for @alpineBootTasks.
  ///
  /// In en, this message translates to:
  /// **'Boot Tasks'**
  String get alpineBootTasks;

  /// No description provided for @alpineBootTasksDesc.
  ///
  /// In en, this message translates to:
  /// **'When ClawBot opens, enabled tasks are checked in the background and commands are started in the corresponding ReTerminal session. Suitable for persistent services.'**
  String get alpineBootTasksDesc;

  /// No description provided for @alpineAddTask.
  ///
  /// In en, this message translates to:
  /// **'Add Task'**
  String get alpineAddTask;

  /// No description provided for @alpineOpenTerminal.
  ///
  /// In en, this message translates to:
  /// **'Open Terminal'**
  String get alpineOpenTerminal;

  /// No description provided for @alpineNoTasksDesc.
  ///
  /// In en, this message translates to:
  /// **'No tasks. You can add persistent commands like `python app.py`, `node server.js`, or `./start.sh`.'**
  String get alpineNoTasksDesc;

  /// No description provided for @alpineBootOnAppOpen.
  ///
  /// In en, this message translates to:
  /// **'Start after app opens on boot'**
  String get alpineBootOnAppOpen;

  /// No description provided for @alpineNotEnabled.
  ///
  /// In en, this message translates to:
  /// **'Not enabled'**
  String get alpineNotEnabled;

  /// No description provided for @alpineRunning.
  ///
  /// In en, this message translates to:
  /// **'Running'**
  String get alpineRunning;

  /// No description provided for @alpineStartNow.
  ///
  /// In en, this message translates to:
  /// **'Start Now'**
  String get alpineStartNow;

  /// No description provided for @alpineEdit.
  ///
  /// In en, this message translates to:
  /// **'Edit'**
  String get alpineEdit;

  /// No description provided for @alpineVersionDetected.
  ///
  /// In en, this message translates to:
  /// **'Version detected'**
  String get alpineVersionDetected;

  /// No description provided for @alpineVersionNotFound.
  ///
  /// In en, this message translates to:
  /// **'Not detected'**
  String get alpineVersionNotFound;

  /// No description provided for @alpineTaskNameHint.
  ///
  /// In en, this message translates to:
  /// **'Enter task name'**
  String get alpineTaskNameHint;

  /// No description provided for @alpineCommandHint.
  ///
  /// In en, this message translates to:
  /// **'Enter start command'**
  String get alpineCommandHint;

  /// No description provided for @alpineEditBootTask.
  ///
  /// In en, this message translates to:
  /// **'Edit Boot Task'**
  String get alpineEditBootTask;

  /// No description provided for @alpineAddBootTask.
  ///
  /// In en, this message translates to:
  /// **'Add Boot Task'**
  String get alpineAddBootTask;

  /// No description provided for @alpineTaskName.
  ///
  /// In en, this message translates to:
  /// **'Task Name'**
  String get alpineTaskName;

  /// No description provided for @alpineTaskNameExample.
  ///
  /// In en, this message translates to:
  /// **'e.g., Local API service'**
  String get alpineTaskNameExample;

  /// No description provided for @alpineStartCommand.
  ///
  /// In en, this message translates to:
  /// **'Start Command'**
  String get alpineStartCommand;

  /// No description provided for @alpineCommandExample.
  ///
  /// In en, this message translates to:
  /// **'e.g., python app.py or pnpm start'**
  String get alpineCommandExample;

  /// No description provided for @alpineWorkDir.
  ///
  /// In en, this message translates to:
  /// **'Working Directory'**
  String get alpineWorkDir;

  /// No description provided for @alpineBootAutoStart.
  ///
  /// In en, this message translates to:
  /// **'Auto-start when ClawBot opens'**
  String get alpineBootAutoStart;

  /// No description provided for @alpineDevEnv.
  ///
  /// In en, this message translates to:
  /// **'Dev Environment'**
  String get alpineDevEnv;

  /// No description provided for @alpineAiAgent.
  ///
  /// In en, this message translates to:
  /// **'AI Agent'**
  String get alpineAiAgent;

  /// No description provided for @alpineEnvConfig.
  ///
  /// In en, this message translates to:
  /// **'Environment Config'**
  String get alpineEnvConfig;

  /// No description provided for @alpineWorkDirValue.
  ///
  /// In en, this message translates to:
  /// **'Working directory: {dir}'**
  String alpineWorkDirValue(Object dir);

  /// No description provided for @workspaceEmbeddingRetrieval.
  ///
  /// In en, this message translates to:
  /// **'Memory Embedding Retrieval'**
  String get workspaceEmbeddingRetrieval;

  /// No description provided for @chatHistoryStartConversation.
  ///
  /// In en, this message translates to:
  /// **'Start a conversation'**
  String get chatHistoryStartConversation;

  /// No description provided for @homeDrawerSearching.
  ///
  /// In en, this message translates to:
  /// **'Searching conversations...'**
  String get homeDrawerSearching;

  /// No description provided for @homeDrawerNoResults.
  ///
  /// In en, this message translates to:
  /// **'No matching conversations found'**
  String get homeDrawerNoResults;

  /// No description provided for @homeDrawerSearchHint2.
  ///
  /// In en, this message translates to:
  /// **'Try shorter keywords or rephrase your search'**
  String get homeDrawerSearchHint2;

  /// No description provided for @homeDrawerSearchResults.
  ///
  /// In en, this message translates to:
  /// **'Search results'**
  String get homeDrawerSearchResults;

  /// No description provided for @homeDrawerResultCount.
  ///
  /// In en, this message translates to:
  /// **'results'**
  String get homeDrawerResultCount;

  /// No description provided for @homeDrawerScheduled.
  ///
  /// In en, this message translates to:
  /// **'Scheduled'**
  String get homeDrawerScheduled;

  /// No description provided for @homeDrawerScheduledTasks.
  ///
  /// In en, this message translates to:
  /// **'Scheduled tasks'**
  String get homeDrawerScheduledTasks;

  /// No description provided for @homeDrawerPinnedConversations.
  ///
  /// In en, this message translates to:
  /// **'Pinned conversations'**
  String get homeDrawerPinnedConversations;

  /// No description provided for @homeDrawerAgentSection.
  ///
  /// In en, this message translates to:
  /// **'Agent'**
  String get homeDrawerAgentSection;

  /// No description provided for @homeDrawerClawBotAiSection.
  ///
  /// In en, this message translates to:
  /// **'ClawBotAi'**
  String get homeDrawerClawBotAiSection;

  /// No description provided for @homeDrawerChatOnlySection.
  ///
  /// In en, this message translates to:
  /// **'Pure chat'**
  String get homeDrawerChatOnlySection;

  /// No description provided for @homeDrawerAgentNoProject.
  ///
  /// In en, this message translates to:
  /// **'Other'**
  String get homeDrawerAgentNoProject;

  /// No description provided for @homeDrawerGreeting.
  ///
  /// In en, this message translates to:
  /// **'Hello!'**
  String get homeDrawerGreeting;

  /// No description provided for @homeDrawerWelcome.
  ///
  /// In en, this message translates to:
  /// **'Welcome to ClawBot'**
  String get homeDrawerWelcome;

  /// No description provided for @homeDrawerDawnGreeting.
  ///
  /// In en, this message translates to:
  /// **'Late night'**
  String get homeDrawerDawnGreeting;

  /// No description provided for @homeDrawerDawnSub.
  ///
  /// In en, this message translates to:
  /// **'Still awake?'**
  String get homeDrawerDawnSub;

  /// No description provided for @homeDrawerDawnGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Before dawn'**
  String get homeDrawerDawnGreeting2;

  /// No description provided for @homeDrawerDawnSub2.
  ///
  /// In en, this message translates to:
  /// **'Early bird, take care!'**
  String get homeDrawerDawnSub2;

  /// No description provided for @homeDrawerDawnGreeting3.
  ///
  /// In en, this message translates to:
  /// **'Quiet midnight'**
  String get homeDrawerDawnGreeting3;

  /// No description provided for @homeDrawerDawnSub3.
  ///
  /// In en, this message translates to:
  /// **'Remember to get some rest.'**
  String get homeDrawerDawnSub3;

  /// No description provided for @homeDrawerMorningGreeting.
  ///
  /// In en, this message translates to:
  /// **'Good morning!'**
  String get homeDrawerMorningGreeting;

  /// No description provided for @homeDrawerMorningSub.
  ///
  /// In en, this message translates to:
  /// **'Start your day with energy'**
  String get homeDrawerMorningSub;

  /// No description provided for @homeDrawerMorningGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Morning!'**
  String get homeDrawerMorningGreeting2;

  /// No description provided for @homeDrawerMorningSub2.
  ///
  /// In en, this message translates to:
  /// **'A new day has begun'**
  String get homeDrawerMorningSub2;

  /// No description provided for @homeDrawerForenoonGreeting.
  ///
  /// In en, this message translates to:
  /// **'Good forenoon!'**
  String get homeDrawerForenoonGreeting;

  /// No description provided for @homeDrawerForenoonSub.
  ///
  /// In en, this message translates to:
  /// **'Take a quick shoulder stretch'**
  String get homeDrawerForenoonSub;

  /// No description provided for @homeDrawerForenoonGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Great momentum!'**
  String get homeDrawerForenoonGreeting2;

  /// No description provided for @homeDrawerForenoonSub2.
  ///
  /// In en, this message translates to:
  /// **'Keep it going'**
  String get homeDrawerForenoonSub2;

  /// No description provided for @homeDrawerLunchGreeting.
  ///
  /// In en, this message translates to:
  /// **'Lunch time!'**
  String get homeDrawerLunchGreeting;

  /// No description provided for @homeDrawerLunchSub.
  ///
  /// In en, this message translates to:
  /// **'Have a proper meal'**
  String get homeDrawerLunchSub;

  /// No description provided for @homeDrawerLunchGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Good noon~'**
  String get homeDrawerLunchGreeting2;

  /// No description provided for @homeDrawerLunchSub2.
  ///
  /// In en, this message translates to:
  /// **'Take a short break after lunch'**
  String get homeDrawerLunchSub2;

  /// No description provided for @homeDrawerLunchGreeting3.
  ///
  /// In en, this message translates to:
  /// **'Not sure what to eat?'**
  String get homeDrawerLunchGreeting3;

  /// No description provided for @homeDrawerLunchSub3.
  ///
  /// In en, this message translates to:
  /// **'Let ClawBot recommend for you'**
  String get homeDrawerLunchSub3;

  /// No description provided for @homeDrawerAfternoonGreeting.
  ///
  /// In en, this message translates to:
  /// **'Time for a tea break'**
  String get homeDrawerAfternoonGreeting;

  /// No description provided for @homeDrawerAfternoonSub.
  ///
  /// In en, this message translates to:
  /// **'You've got this!'**
  String get homeDrawerAfternoonSub;

  /// No description provided for @homeDrawerAfternoonGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Look away for a bit'**
  String get homeDrawerAfternoonGreeting2;

  /// No description provided for @homeDrawerAfternoonSub2.
  ///
  /// In en, this message translates to:
  /// **'Refresh your eyes for a moment'**
  String get homeDrawerAfternoonSub2;

  /// No description provided for @homeDrawerEveningGreeting.
  ///
  /// In en, this message translates to:
  /// **'Take it easy on the way home'**
  String get homeDrawerEveningGreeting;

  /// No description provided for @homeDrawerEveningSub.
  ///
  /// In en, this message translates to:
  /// **'Relax tonight'**
  String get homeDrawerEveningSub;

  /// No description provided for @homeDrawerEveningGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Evening breeze'**
  String get homeDrawerEveningGreeting2;

  /// No description provided for @homeDrawerEveningSub2.
  ///
  /// In en, this message translates to:
  /// **'Feels nice, doesn't it?'**
  String get homeDrawerEveningSub2;

  /// No description provided for @homeDrawerEveningGreeting3.
  ///
  /// In en, this message translates to:
  /// **'Long day today'**
  String get homeDrawerEveningGreeting3;

  /// No description provided for @homeDrawerEveningSub3.
  ///
  /// In en, this message translates to:
  /// **'Treat yourself to a good meal'**
  String get homeDrawerEveningSub3;

  /// No description provided for @homeDrawerNightGreeting.
  ///
  /// In en, this message translates to:
  /// **'Good evening!'**
  String get homeDrawerNightGreeting;

  /// No description provided for @homeDrawerNightSub.
  ///
  /// In en, this message translates to:
  /// **'Enjoy your own time'**
  String get homeDrawerNightSub;

  /// No description provided for @homeDrawerNightGreeting2.
  ///
  /// In en, this message translates to:
  /// **'Night is settling in'**
  String get homeDrawerNightGreeting2;

  /// No description provided for @homeDrawerNightSub2.
  ///
  /// In en, this message translates to:
  /// **'Get ready to rest earlier'**
  String get homeDrawerNightSub2;

  /// No description provided for @homeDrawerNightGreeting3.
  ///
  /// In en, this message translates to:
  /// **'Time to rest'**
  String get homeDrawerNightGreeting3;

  /// No description provided for @homeDrawerNightSub3.
  ///
  /// In en, this message translates to:
  /// **'Let ClawBot set an alarm for you'**
  String get homeDrawerNightSub3;

  /// No description provided for @homeDrawerLateNightGreeting.
  ///
  /// In en, this message translates to:
  /// **'Put the phone down and sleep earlier'**
  String get homeDrawerLateNightGreeting;

  /// No description provided for @homeDrawerLateNightSub.
  ///
  /// In en, this message translates to:
  /// **'Recharge for tomorrow'**
  String get homeDrawerLateNightSub;

  /// No description provided for @homeDrawerLateNightGreeting2.
  ///
  /// In en, this message translates to:
  /// **'It is late'**
  String get homeDrawerLateNightGreeting2;

  /// No description provided for @homeDrawerLateNightSub2.
  ///
  /// In en, this message translates to:
  /// **'Say good night to today'**
  String get homeDrawerLateNightSub2;

  /// No description provided for @dialogCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get dialogCancel;

  /// No description provided for @dialogConfirm.
  ///
  /// In en, this message translates to:
  /// **'Confirm'**
  String get dialogConfirm;

  /// No description provided for @dialogOk.
  ///
  /// In en, this message translates to:
  /// **'OK'**
  String get dialogOk;

  /// No description provided for @dialogLoading.
  ///
  /// In en, this message translates to:
  /// **'Loading'**
  String get dialogLoading;

  /// No description provided for @dialogPleaseWait.
  ///
  /// In en, this message translates to:
  /// **'Please wait...'**
  String get dialogPleaseWait;

  /// No description provided for @webviewDownloading.
  ///
  /// In en, this message translates to:
  /// **'Downloading, please wait...'**
  String get webviewDownloading;

  /// No description provided for @webviewDownloadStarted.
  ///
  /// In en, this message translates to:
  /// **'Download started...'**
  String get webviewDownloadStarted;

  /// No description provided for @webviewImageSaved.
  ///
  /// In en, this message translates to:
  /// **'Image saved to gallery'**
  String get webviewImageSaved;

  /// No description provided for @webviewFileSavedDownloads.
  ///
  /// In en, this message translates to:
  /// **'File saved to Downloads'**
  String get webviewFileSavedDownloads;

  /// No description provided for @webviewFileSaved.
  ///
  /// In en, this message translates to:
  /// **'File downloaded: {fileName}'**
  String webviewFileSaved(Object fileName);

  /// No description provided for @webviewDownloadFailed.
  ///
  /// In en, this message translates to:
  /// **'Download failed'**
  String get webviewDownloadFailed;

  /// No description provided for @webviewBrowse.
  ///
  /// In en, this message translates to:
  /// **'Web Browser'**
  String get webviewBrowse;

  /// No description provided for @webviewRefresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh'**
  String get webviewRefresh;

  /// No description provided for @webviewLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Page load failed'**
  String get webviewLoadFailed;

  /// No description provided for @webviewUnknownError.
  ///
  /// In en, this message translates to:
  /// **'Unknown error'**
  String get webviewUnknownError;

  /// No description provided for @webviewReload.
  ///
  /// In en, this message translates to:
  /// **'Reload'**
  String get webviewReload;

  /// No description provided for @openclawBaseUrlEmpty.
  ///
  /// In en, this message translates to:
  /// **'OpenClaw Base URL is empty, please configure first'**
  String get openclawBaseUrlEmpty;

  /// No description provided for @openclawConnected.
  ///
  /// In en, this message translates to:
  /// **'OpenClaw connected successfully, Gateway protocol OK'**
  String get openclawConnected;

  /// No description provided for @openclawConnectedNoChallenge.
  ///
  /// In en, this message translates to:
  /// **'OpenClaw connected but no challenge received, check Gateway version'**
  String get openclawConnectedNoChallenge;

  /// No description provided for @openclawTimeout.
  ///
  /// In en, this message translates to:
  /// **'OpenClaw connection timeout, check service address and network'**
  String get openclawTimeout;

  /// No description provided for @openclawFailed.
  ///
  /// In en, this message translates to:
  /// **'OpenClaw connection failed: {error}'**
  String openclawFailed(Object error);

  /// No description provided for @chatHistoryExpandAll.
  ///
  /// In en, this message translates to:
  /// **'Expand all dates'**
  String get chatHistoryExpandAll;

  /// No description provided for @chatHistoryCollapseAll.
  ///
  /// In en, this message translates to:
  /// **'Collapse all dates'**
  String get chatHistoryCollapseAll;

  /// No description provided for @chatHistoryMessageCount.
  ///
  /// In en, this message translates to:
  /// **'{count} messages'**
  String chatHistoryMessageCount(Object count);

  /// No description provided for @chatHistoryUntitled.
  ///
  /// In en, this message translates to:
  /// **'Untitled conversation'**
  String get chatHistoryUntitled;

  /// No description provided for @authContinueTaskRequires.
  ///
  /// In en, this message translates to:
  /// **'Continue task only requires: {permissions}'**
  String authContinueTaskRequires(Object permissions);

  /// No description provided for @authSetPermissions.
  ///
  /// In en, this message translates to:
  /// **'Set Permissions'**
  String get authSetPermissions;

  /// No description provided for @authPermissionsSafe.
  ///
  /// In en, this message translates to:
  /// **'Don't worry, you can revoke these permissions anytime'**
  String get authPermissionsSafe;

  /// No description provided for @authCheckingPermissions.
  ///
  /// In en, this message translates to:
  /// **'Checking permissions...'**
  String get authCheckingPermissions;

  /// No description provided for @authContinueTask.
  ///
  /// In en, this message translates to:
  /// **'Continue Task'**
  String get authContinueTask;

  /// No description provided for @permissionAccessibility.
  ///
  /// In en, this message translates to:
  /// **'Accessibility permission'**
  String get permissionAccessibility;

  /// No description provided for @permissionAccessibilityAndroidGui.
  ///
  /// In en, this message translates to:
  /// **'Android GUI Accessibility permission'**
  String get permissionAccessibilityAndroidGui;
}

class _AppLocalizationsDelegate
    extends LocalizationsDelegate<AppLocalizations> {
  const _AppLocalizationsDelegate();

  @override
  Future<AppLocalizations> load(Locale locale) {
    return SynchronousFuture<AppLocalizations>(lookupAppLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['ar', 'en', 'pt'].contains(locale.languageCode);

  @override
  bool shouldReload(_AppLocalizationsDelegate old) => false;
}

AppLocalizations lookupAppLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'ar':
      return AppLocalizationsAr();
    case 'en':
      return AppLocalizationsEn();
    case 'pt':
      return AppLocalizationsPt();
  }

  throw FlutterError(
    'AppLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
    'an issue with the localizations generation tool. Please file an issue '
    'on GitHub with a reproducible sample app and the gen-l10n configuration '
    'that was used.',
  );
}
