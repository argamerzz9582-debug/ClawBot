import 'dart:async';

import 'package:ui/widgets/clawbot_adaptive_layout.dart';
import 'package:ui/widgets/flclash/page_activity.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';
import 'package:ui/services/model_provider_config_service.dart';
import 'package:ui/services/model_vendor_catalog.dart';
import 'package:ui/services/scene_model_config_service.dart';
import 'package:ui/services/voice_playback_coordinator.dart';
import 'package:ui/theme/theme_context.dart';
import 'package:ui/utils/ui.dart';
import 'package:ui/widgets/agent_avatar.dart';
import 'package:ui/widgets/common_app_bar.dart';
import 'package:ui/widgets/clawbot_menu.dart';
import 'package:ui/widgets/provider_vendor_icon.dart';
import 'package:ui/l10n/l10n.dart';
import 'package:ui/widgets/settings_section_title.dart';
import 'package:ui/widgets/settings_ui.dart';
import 'package:ui/theme/app_text_styles.dart';

typedef _SceneModelChoice = ({String providerProfileId, String modelId});

const _SceneModelChoice _defaultSceneModelChoice = (
  providerProfileId: '',
  modelId: '',
);

class SceneModelSettingPage extends StatefulWidget {
  const SceneModelSettingPage({super.key});

  @override
  State<SceneModelSettingPage> createState() => _SceneModelSettingPageState();
}

class _SceneModelSettingPageState extends State<SceneModelSettingPage>
    with FlClashPageLoadMixin {
  static const List<String> _sceneOrder = [
    'scene.dispatch.model',
    'scene.voice',
    'scene.conversation.title',
    'scene.compactor.context.chat',
    'scene.memory.embedding',
    'scene.memory.rollup',
  ];

  static const Map<String, String> _sceneDisplayNameMap = {
    'scene.dispatch.model': 'Agent',
    'scene.voice': 'Speech synthesis',
    'scene.vlm.operation.primary': 'GUI',
    'scene.compactor.context.chat': 'Chat Compactor',
    'scene.memory.embedding': 'Memory Embed',
    'scene.memory.rollup': 'Memory Rollup',
  };

  static const Map<String, String> _sceneTooltipMap = {
    'scene.dispatch.model': 'Responsible for mission understanding and shunt decision making',
    'scene.voice': 'Responsible for the assistant reply of voice synthesis and playback',
    'scene.vlm.operation.primary': 'Responsible for Android GUI Observation and action decision',
    'scene.compactor.context.chat': 'Responsible for chatting history compression summary',
    'scene.memory.embedding': 'Embedded Models Responsible for Workspace Memory Vector Retrieval',
    'scene.memory.rollup': 'Responsible for the night memory strategy model',
  };
  static const String _officialSourceType = 'clawbot_official';
  static const String _textCapability = 'text';
  static const String _embeddingCapability = 'embedding';

  bool _titleEnabled = true;
  bool _savingTitle = false;
  bool _savingVoice = false;
  bool _isLoading = true;
  bool _isRefreshingModels = false;
  Completer<void>? _providerRefreshCompleter;
  Map<String, Future<void>> _officialCapabilityRefreshes = {};
  int _providerRefreshGeneration = 0;
  List<SceneCatalogItem> _catalog = const [];
  List<SceneModelBindingEntry> _bindings = const [];
  List<ModelProviderProfileSummary> _profiles = const [];
  SceneVoiceConfig _voiceConfig = const SceneVoiceConfig();
  Map<String, List<ProviderModelOption>> _providerModelsByProfileId = {};
  Map<String, Map<String, List<ProviderModelOption>>>
  _officialProviderModelsByCapability = {};
  Set<String> _savingSceneIds = <String>{};
  Set<String> _loadingSceneModelIds = <String>{};
  @override
  void initState() {
    super.initState();
    _loadData();
  }

  List<SceneCatalogItem> get _orderedCatalog {
    final map = {
      for (final item in _catalog)
        if (item.sceneId != 'scene.compactor.context' &&
            (!_voiceConfig.usesSpeechProvider ||
                item.sceneId != VoicePlaybackCoordinator.sceneVoiceId))
          item.sceneId: item,
    };

    final ordered = <SceneCatalogItem>[];
    for (final sceneId in _sceneOrder) {
      final item = map.remove(sceneId);
      if (item != null) {
        ordered.add(item);
      }
    }
    ordered.addAll(map.values);
    return ordered;
  }

  Map<String, SceneModelBindingEntry> get _bindingMap {
    return {for (final item in _bindings) item.sceneId: item};
  }

  Color get _pageBackground => context.clawbotPalette.pageBackground;
  Color get _primaryTextColor => context.clawbotPalette.textPrimary;
  Color get _secondaryTextColor => context.clawbotPalette.textSecondary;
  Color get _tertiaryTextColor => context.clawbotPalette.textTertiary;
  String _sceneDisplayName(String sceneId) {
    if (sceneId == 'scene.conversation.title') {
      return 'Conversation title';
    }
    return _sceneDisplayNameMap[sceneId] ?? sceneId;
  }

  String _sceneTooltip(SceneCatalogItem item) {
    if (item.sceneId == 'scene.conversation.title') {
      return 'Generate a title after the first successful reply';
    }
    final mapped = _sceneTooltipMap[item.sceneId];
    if (mapped != null) {
      return context.trLegacy(mapped);
    }
    if (item.description.trim().isNotEmpty) {
      return context.trLegacy(item.description.trim());
    }
    return item.sceneId;
  }

  bool _isSavingScene(String sceneId) {
    return _savingSceneIds.contains(sceneId);
  }

  bool _isAgentScene(String sceneId) {
    return sceneId == 'scene.dispatch.model';
  }

  String _modelCapabilityForScene(String sceneId) {
    if (sceneId == 'scene.memory.embedding') {
      return _embeddingCapability;
    }
    return _textCapability;
  }

  Set<String> get _requiredOfficialCapabilities => {
    for (final scene in _catalog) _modelCapabilityForScene(scene.sceneId),
  };

  bool _isOfficialProfile(ModelProviderProfileSummary profile) =>
      profile.sourceType == _officialSourceType;

  Map<String, List<ProviderModelOption>> _modelsForScene(
    SceneCatalogItem scene,
  ) {
    final capability = _modelCapabilityForScene(scene.sceneId);
    return {
      for (final profile in _profiles)
        profile.id: _isOfficialProfile(profile)
            ? (_officialProviderModelsByCapability[capability]?[profile.id] ??
                  const <ProviderModelOption>[])
            : (_providerModelsByProfileId[profile.id] ??
                  const <ProviderModelOption>[]),
    };
  }

  bool _isOfficialCapabilityLoaded(String capability) {
    final officialProfiles = _profiles.where(_isOfficialProfile).toList();
    if (officialProfiles.isEmpty) {
      return true;
    }
    final loaded = _officialProviderModelsByCapability[capability];
    return loaded != null &&
        officialProfiles.every((profile) => loaded.containsKey(profile.id));
  }

  Future<void> _ensureOfficialCapabilityLoaded(String capability) async {
    if (_isOfficialCapabilityLoaded(capability)) {
      return;
    }
    final capabilityRefresh = _officialCapabilityRefreshes[capability];
    if (capabilityRefresh != null) {
      await capabilityRefresh;
      return;
    }
    await _refreshProviderModelsInBackground();
  }

  Future<void> _loadData({bool showLoading = true}) async {
    if (!await waitForPageReady() || !mounted) return;
    if (showLoading && mounted) {
      setState(() => _isLoading = true);
    }
    try {
      final results = await Future.wait<dynamic>([
        SceneModelConfigService.getSceneCatalog(),
        SceneModelConfigService.getSceneModelBindings(),
        ModelProviderConfigService.listProfiles(),
        SceneModelConfigService.getSceneVoiceConfig(),
        SceneModelConfigService.getSceneTitleEnabled(),
      ]);
      if (!await waitForPageReady() || !mounted) return;

      final catalog = results[0] as List<SceneCatalogItem>;
      final bindings = results[1] as List<SceneModelBindingEntry>;
      final profilesPayload = results[2] as ModelProviderProfilesPayload;
      final voiceConfig = results[3] as SceneVoiceConfig;
      final providerModelsByProfileId = <String, List<ProviderModelOption>>{};
      for (final profile in profilesPayload.profiles) {
        providerModelsByProfileId[profile.id] = _isOfficialProfile(profile)
            ? const <ProviderModelOption>[]
            : await ModelProviderConfigService.getStoredModelOptionsForProfile(
                profile.id,
                profile: profile,
                enrichMetadata: false,
              );
      }

      if (!await waitForPageReady() || !mounted) return;
      setState(() {
        _catalog = catalog;
        _bindings = bindings;
        _profiles = profilesPayload.profiles;
        _voiceConfig = voiceConfig;
        _titleEnabled = results[4] as bool;
        _providerModelsByProfileId = providerModelsByProfileId;
        _officialProviderModelsByCapability = {};
      });
      _scheduleMetadataRefresh(
        profiles: profilesPayload.profiles,
        providerModelsByProfileId: providerModelsByProfileId,
      );
      if (profilesPayload.profiles.any(_isOfficialProfile)) {
        unawaited(_refreshProviderModelsInBackground());
      }
    } catch (_) {
      if (!await waitForPageReady() || !mounted) return;
      showToast(context.l10n.sceneModelLoadFailed, type: ToastType.error);
    } finally {
      if (showLoading && await waitForPageReady() && mounted) {
        setState(() => _isLoading = false);
      }
    }
  }

  Future<void> _saveVoiceConfig(SceneVoiceConfig config) async {
    if (_savingVoice) return;
    setState(() => _savingVoice = true);
    try {
      final saved = await SceneModelConfigService.saveSceneVoiceConfig(config);
      if (!mounted) return;
      setState(() => _voiceConfig = saved);
      await VoicePlaybackCoordinator.instance.refreshConfiguration();
      if (mounted) {
        showToast(context.trLegacy('Voice settings are saved.'), type: ToastType.success);
      }
    } catch (error) {
      if (mounted) {
        showToast(context.trLegacy('Failed voice settings: $error'), type: ToastType.error);
      }
    } finally {
      if (mounted) setState(() => _savingVoice = false);
    }
  }

  void _scheduleMetadataRefresh({
    required List<ModelProviderProfileSummary> profiles,
    required Map<String, List<ProviderModelOption>> providerModelsByProfileId,
  }) {
    if (!providerModelsByProfileId.values.any((models) => models.isNotEmpty)) {
      return;
    }
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted ||
          !identical(_providerModelsByProfileId, providerModelsByProfileId)) {
        return;
      }
      unawaited(
        _refreshMetadata(
          profiles: profiles,
          providerModelsByProfileId: providerModelsByProfileId,
        ),
      );
    });
  }

  Future<void> _refreshMetadata({
    required List<ModelProviderProfileSummary> profiles,
    required Map<String, List<ProviderModelOption>> providerModelsByProfileId,
  }) async {
    if (!await waitForPageReady() || !mounted) return;
    final enrichedEntries =
        await Future.wait<MapEntry<String, List<ProviderModelOption>>>(
          profiles.map((profile) async {
            final models =
                providerModelsByProfileId[profile.id] ??
                const <ProviderModelOption>[];
            return MapEntry(
              profile.id,
              await ModelProviderConfigService.enrichModelsForProfile(
                profileId: profile.id,
                providerName: profile.name,
                apiBase: profile.baseUrl,
                models: models,
              ),
            );
          }),
        );
    if (!await waitForPageReady() ||
        !identical(_providerModelsByProfileId, providerModelsByProfileId)) {
      return;
    }
    setState(() {
      _providerModelsByProfileId = <String, List<ProviderModelOption>>{
        ...providerModelsByProfileId,
        for (final entry in enrichedEntries) entry.key: entry.value,
      };
    });
  }

  Future<void> _refreshProviderModelsInBackground() async {
    if (!await waitForPageReady() || !mounted) return;
    if (_isRefreshingModels) {
      await _providerRefreshCompleter?.future;
      return;
    }
    final refreshCompleter = Completer<void>();
    _providerRefreshCompleter = refreshCompleter;
    final refreshGeneration = ++_providerRefreshGeneration;
    _isRefreshingModels = true;
    try {
      final snapshots = List<ModelProviderProfileSummary>.from(_profiles);
      final nextOfficialModels = {
        for (final capabilityEntry
            in _officialProviderModelsByCapability.entries)
          capabilityEntry.key: {
            for (final profileEntry in capabilityEntry.value.entries)
              profileEntry.key: List<ProviderModelOption>.from(
                profileEntry.value,
              ),
          },
      };
      final officialProfiles = snapshots.where(_isOfficialProfile).toList();
      if (officialProfiles.isEmpty) {
        return;
      }
      final capabilityRefreshes = <String, Future<void>>{
        for (final capability in _requiredOfficialCapabilities)
          capability: _refreshOfficialCapability(
            capability: capability,
            profiles: officialProfiles,
            refreshGeneration: refreshGeneration,
            target: nextOfficialModels,
          ),
      };
      _officialCapabilityRefreshes = capabilityRefreshes;
      await Future.wait(capabilityRefreshes.values);

      if (!await waitForPageReady() ||
          !_isProviderRefreshActive(refreshGeneration)) {
        return;
      }
      setState(() {
        _officialProviderModelsByCapability = nextOfficialModels;
      });
    } catch (_) {
      if (mounted && _isProviderRefreshActive(refreshGeneration)) {
        showToast(context.l10n.sceneModelLoadFailed, type: ToastType.error);
      }
    } finally {
      if (refreshGeneration == _providerRefreshGeneration) {
        _isRefreshingModels = false;
        _officialCapabilityRefreshes = {};
      }
      if (!refreshCompleter.isCompleted) {
        refreshCompleter.complete();
      }
      if (identical(_providerRefreshCompleter, refreshCompleter)) {
        _providerRefreshCompleter = null;
      }
    }
  }

  Future<void> _refreshOfficialCapability({
    required String capability,
    required List<ModelProviderProfileSummary> profiles,
    required int refreshGeneration,
    required Map<String, Map<String, List<ProviderModelOption>>> target,
  }) async {
    final capabilityModels = <String, List<ProviderModelOption>>{
      for (final entry
          in (target[capability] ?? const <String, List<ProviderModelOption>>{})
              .entries)
        entry.key: List<ProviderModelOption>.from(entry.value),
    };
    for (final profile in profiles) {
      if (!_isProviderRefreshActive(refreshGeneration)) return;
      try {
        capabilityModels[profile.id] = await _fetchModelsForSnapshot(
          profile,
          refreshGeneration: refreshGeneration,
          capability: capability,
        );
      } catch (_) {
        capabilityModels[profile.id] = const [];
      }
    }
    if (!_isProviderRefreshActive(refreshGeneration)) return;
    target[capability] = capabilityModels;
    setState(() {
      _officialProviderModelsByCapability = {
        ..._officialProviderModelsByCapability,
        capability: {
          for (final entry in capabilityModels.entries)
            entry.key: List<ProviderModelOption>.from(entry.value),
        },
      };
    });
  }

  Future<List<ProviderModelOption>> _fetchModelsForSnapshot(
    ModelProviderProfileSummary snapshot, {
    required int refreshGeneration,
    String? capability,
  }) async {
    if (!_isProviderRefreshActive(refreshGeneration)) return const [];
    final current = _findProfile(_profiles, snapshot.id);
    if (current == null || !_sameProviderSnapshot(snapshot, current)) {
      return const [];
    }
    final models = await ModelProviderConfigService.fetchModels(
      apiBase: snapshot.baseUrl,
      profileId: snapshot.id,
      providerName: snapshot.name,
      capability: capability,
      forceRefresh: true,
    );
    if (!_isProviderRefreshActive(refreshGeneration)) return const [];
    final latestPayload = await ModelProviderConfigService.listProfiles();
    if (!_isProviderRefreshActive(refreshGeneration)) return const [];
    final latest = _findProfile(latestPayload.profiles, snapshot.id);
    final local = _findProfile(_profiles, snapshot.id);
    if (latest == null ||
        local == null ||
        !_sameProviderSnapshot(snapshot, latest) ||
        !_sameProviderSnapshot(snapshot, local)) {
      return const [];
    }
    return models;
  }

  bool _isProviderRefreshActive(int generation) =>
      mounted &&
      _isRefreshingModels &&
      generation == _providerRefreshGeneration;

  ModelProviderProfileSummary? _findProfile(
    List<ModelProviderProfileSummary> profiles,
    String id,
  ) {
    for (final profile in profiles) {
      if (profile.id == id) return profile;
    }
    return null;
  }

  bool _sameProviderSnapshot(
    ModelProviderProfileSummary left,
    ModelProviderProfileSummary right,
  ) =>
      left.id == right.id &&
      left.baseUrl == right.baseUrl &&
      left.revision == right.revision &&
      left.sourceType == right.sourceType &&
      left.configured == right.configured;

  Future<void> _saveSceneBinding({
    required SceneCatalogItem scene,
    required String providerProfileId,
    required String modelId,
  }) async {
    final sceneId = scene.sceneId;
    final current = _bindingMap[sceneId];
    if (current?.providerProfileId == providerProfileId &&
        current?.modelId == modelId) {
      return;
    }
    if (!SceneModelConfigService.isValidModelName(modelId)) {
      showToast(context.l10n.sceneModelInvalidModelId, type: ToastType.error);
      return;
    }

    setState(() {
      _savingSceneIds = {..._savingSceneIds, sceneId};
    });
    try {
      final bindings = await SceneModelConfigService.saveSceneModelBinding(
        sceneId: sceneId,
        providerProfileId: providerProfileId,
        modelId: modelId,
      );
      if (!mounted) return;
      setState(() {
        _bindings = bindings;
      });
      if (sceneId == VoicePlaybackCoordinator.sceneVoiceId) {
        await VoicePlaybackCoordinator.instance.refreshConfiguration();
      }
      if (!mounted) return;
      showToast(
        context.l10n.sceneModelBoundToast(_sceneDisplayName(sceneId), modelId),
        type: ToastType.success,
      );
    } catch (e) {
      if (!mounted) return;
      showToast(
        context.l10n.sceneModelSaveFailed(
          _sceneDisplayName(sceneId),
          e.toString(),
        ),
        type: ToastType.error,
      );
    } finally {
      if (mounted) {
        setState(() {
          _savingSceneIds = {..._savingSceneIds}..remove(sceneId);
        });
      }
    }
  }

  Future<void> _prepareSceneSelector(SceneCatalogItem scene) async {
    final sceneId = scene.sceneId;
    if (_loadingSceneModelIds.contains(sceneId)) {
      return;
    }
    final capability = _modelCapabilityForScene(sceneId);
    if (!_isOfficialCapabilityLoaded(capability)) {
      setState(() {
        _loadingSceneModelIds = {..._loadingSceneModelIds, sceneId};
      });
      try {
        await _ensureOfficialCapabilityLoaded(capability);
      } finally {
        if (mounted) {
          setState(() {
            _loadingSceneModelIds = {..._loadingSceneModelIds}..remove(sceneId);
          });
        }
      }
    }
  }

  Widget _buildCard({required Widget child}) {
    return ClawBotSettingsCard(child: child);
  }

  String _selectionLabel(SceneCatalogItem scene) {
    final binding = _bindingMap[scene.sceneId];
    if (binding == null) {
      if (scene.defaultModel.trim().isEmpty) {
        return context.trLegacy('Unbound');
      }
      return context.trLegacy('Default: ${scene.defaultModel}');
    }
    final profile = _profiles.where(
      (item) => item.id == binding.providerProfileId,
    );
    final profileName = profile.isEmpty
        ? 'Provider unavailable'
        : profile.first.name;
    return '$profileName / ${binding.modelId}';
  }

  Widget _buildSceneLabel(SceneCatalogItem scene) {
    return Tooltip(
      message: _sceneTooltip(scene),
      triggerMode: TooltipTriggerMode.tap,
      showDuration: const Duration(seconds: 3),
      child: Row(
        children: [
          Flexible(
            child: Text(
              _sceneDisplayName(scene.sceneId),
              style: TextStyle(
                color: _primaryTextColor,
                fontSize: 15,
                fontWeight: FontWeight.w500,
              ),
              overflow: TextOverflow.ellipsis,
            ),
          ),
          const SizedBox(width: 6),
          if (_isAgentScene(scene.sceneId)) ...[
            const AgentAvatarButton(size: 30, showEditBadge: true),
            const SizedBox(width: 6),
          ],
          Icon(LucideIcons.info, size: 15, color: _tertiaryTextColor),
        ],
      ),
    );
  }

  Widget _buildSceneSelectorField(
    SceneCatalogItem scene, {
    required bool isSaving,
  }) {
    final binding = _bindingMap[scene.sceneId];
    final modelsByProfile = _modelsForScene(scene);
    return Align(
      alignment: Alignment.centerRight,
      child: ClawBotSettingsDropdown<_SceneModelChoice>(
        dropdownKey: Key('scene-model-selector-${scene.sceneId}'),
        value: binding == null
            ? _defaultSceneModelChoice
            : (
                providerProfileId: binding.providerProfileId,
                modelId: binding.modelId,
              ),
        selectedLabel: _selectionLabel(scene),
        maxWidth: 164,
        menuMinWidth: 188,
        menuMaxWidth: 360,
        searchHint: context.trLegacy('Search models or providers'),
        onBeforeOpen: () => _prepareSceneSelector(scene),
        options: [
          for (final profile in _profiles)
            if (profile.configured && !profile.needsPresetCredentials)
              for (final model
                  in modelsByProfile[profile.id] ??
                      const <ProviderModelOption>[])
                ClawBotSettingsOption(
                  value: (providerProfileId: profile.id, modelId: model.id),
                  label: model.id,
                  leading: ProviderVendorIcon(
                    vendor: ModelVendorCatalog.resolve(
                      model.id,
                      ownedBy: model.ownedBy,
                      providerId: model.modelsDevProviderId,
                    ),
                    size: ClawBotMenuStyle.iconSize,
                    forceMonochrome: true,
                    monochromeColor: _primaryTextColor,
                  ),
                  trailingLabel: profile.name,
                  searchText: model.displayName,
                ),
        ],
        onChanged: isSaving
            ? null
            : (selection) {
                if (selection == null || !mounted) return;
                unawaited(
                  _saveSceneBinding(
                    scene: scene,
                    providerProfileId: selection.providerProfileId,
                    modelId: selection.modelId,
                  ),
                );
              },
      ),
    );
  }

  Widget _buildDefaultSceneRow(SceneCatalogItem scene) {
    final isSaving = _isSavingScene(scene.sceneId);
    final isLoadingModels = _loadingSceneModelIds.contains(scene.sceneId);
    final isBusy = isSaving || isLoadingModels;

    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          Expanded(child: _buildSceneLabel(scene)),
          const SizedBox(width: 12),
          _buildSceneSelectorField(scene, isSaving: isBusy),
          if (isBusy) ...[
            const SizedBox(width: 8),
            const SizedBox(
              width: 14,
              height: 14,
              child: CircularProgressIndicator(strokeWidth: 2),
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildSceneRow(SceneCatalogItem scene) {
    if (scene.sceneId != 'scene.conversation.title') {
      return _buildDefaultSceneRow(scene);
    }
    return Column(
      children: [
        _buildDefaultSceneRow(scene),
        Padding(
          padding: const EdgeInsets.only(top: 10, bottom: 4),
          child: Row(
            children: [
              Expanded(
                child: Text(
                  'Automatically name new conversations',
                  style: TextStyle(color: _secondaryTextColor, fontSize: 13),
                ),
              ),
              const SizedBox(width: 12),
              ClawBotSettingsSwitch(
                key: const Key('scene-title-enabled-switch'),
                value: _titleEnabled,
                enabled: !_savingTitle,
                onToggle: _saveTitleEnabled,
              ),
            ],
          ),
        ),
      ],
    );
  }

  Future<void> _saveTitleEnabled(bool enabled) async {
    setState(() => _savingTitle = true);
    try {
      final saved = await SceneModelConfigService.saveSceneTitleEnabled(
        enabled,
      );
      if (mounted) setState(() => _titleEnabled = saved);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              'Could not save setting',
            ),
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _savingTitle = false);
    }
  }

  Widget _buildVoiceSection() {
    final coordinator = VoicePlaybackCoordinator.instance;
    final providers = _voiceConfig.speechProviders;
    final recognizers = providers
        .where((provider) => provider.recognition)
        .toList();
    final recognizer =
        _voiceConfig.recognitionProvider ??
        recognizers.where((provider) => provider.ready).firstOrNull ??
        recognizers.firstOrNull;
    final synthesizer = _voiceConfig.synthesisProvider;
    final voices = synthesizer?.voices ?? const <SpeechVoiceOption>[];
    final voice =
        voices
            .where((voice) => voice.id == _voiceConfig.speechSynthesisVoiceId)
            .firstOrNull ??
        voices.firstOrNull;
    final builtinLabel = 'Scene model';
    final customLabel = 'Custom cURL';
    final synthesisChoice = (
      mode: _voiceConfig.ttsMode,
      id: synthesizer?.id ?? '',
    );
    final missingKey =
        (recognizer != null && !recognizer.ready) ||
        (_voiceConfig.usesSpeechProvider && synthesizer?.ready != true);

    return AnimatedBuilder(
      animation: coordinator,
      builder: (context, _) {
        final bound = coordinator.isVoiceSceneBound;
        final status = bound
            ? 'Connected'
            : 'Not connected';
        final synthesisNote =
            _voiceConfig.usesSpeechProvider && synthesizer != null
            ? 'Text is sent to ${synthesizer.label} when you play a reply or enable automatic reading.'
            : bound
            ? context.trLegacy('Assistant replies support manual playback and automatic reading.')
            : context.trLegacy('The provider and model of the speech synthesis scene are bound to the top and can be played.');

        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (recognizer != null) ...[
              ClawBotSettingsGroup(
                dividerIndent: 54,
                footer: Text(
                  'Your recording is sent to ${recognizer.label} when you finish dictating.',
                ),
                children: [
                  ClawBotSettingsTile(
                    icon: LucideIcons.mic,
                    title: 'Voice input',
                    subtitle: 'Tap to dictate or hold to talk',
                    translateText: false,
                    trailing: ClawBotSettingsSwitch(
                      key: const Key('scene-voice-recognition-switch'),
                      value: _voiceConfig.recognitionProvider != null,
                      enabled:
                          !_savingVoice &&
                          (_voiceConfig.recognitionProvider != null ||
                              recognizer.ready),
                      onToggle: (value) => _saveVoiceConfig(
                        _voiceConfig.copyWith(
                          speechRecognitionProviderId: value
                              ? recognizer.id
                              : '',
                        ),
                      ),
                    ),
                  ),
                  if (recognizers.length > 1 &&
                      _voiceConfig.recognitionProvider != null)
                    ClawBotSettingsTile(
                      icon: LucideIcons.audioLines,
                      title: 'Recognition provider',
                      translateText: false,
                      trailing: ClawBotSettingsDropdown<String>(
                        value: recognizer.id,
                        selectedLabel: recognizer.label,
                        options: [
                          for (final provider in recognizers.where(
                            (provider) => provider.ready,
                          ))
                            ClawBotSettingsOption(
                              value: provider.id,
                              label: provider.label,
                            ),
                        ],
                        onChanged: _savingVoice
                            ? null
                            : (id) {
                                if (id != null) {
                                  _saveVoiceConfig(
                                    _voiceConfig.copyWith(
                                      speechRecognitionProviderId: id,
                                    ),
                                  );
                                }
                              },
                      ),
                    ),
                ],
              ),
              const SizedBox(height: 14),
            ],
            ClawBotSettingsGroup(
              dividerIndent: 54,
              footer: Text(synthesisNote),
              children: [
                ClawBotSettingsTile(
                  icon: LucideIcons.volume2,
                  title: 'Speech synthesis',
                  translateText: false,
                  trailing: ClawBotSettingsDropdown<({String mode, String id})>(
                    dropdownKey: const Key('scene-voice-synthesis-provider'),
                    value: synthesisChoice,
                    selectedLabel: _voiceConfig.usesSpeechProvider
                        ? (synthesizer?.label ?? status)
                        : _voiceConfig.isCustomCurl
                        ? customLabel
                        : builtinLabel,
                    options: [
                      ClawBotSettingsOption(
                        value: (mode: SceneVoiceConfig.ttsModeBuiltin, id: ''),
                        label: builtinLabel,
                      ),
                      if (_voiceConfig.hasCustomCurlCommand)
                        ClawBotSettingsOption(
                          value: (
                            mode: SceneVoiceConfig.ttsModeCustomCurl,
                            id: '',
                          ),
                          label: customLabel,
                        ),
                      for (final provider in providers.where(
                        (provider) => provider.synthesis,
                      ))
                        ClawBotSettingsOption(
                          value: (
                            mode: SceneVoiceConfig.ttsModeProvider,
                            id: provider.id,
                          ),
                          label: provider.label,
                        ),
                    ],
                    onChanged: _savingVoice
                        ? null
                        : (selection) {
                            if (selection == null ||
                                selection == synthesisChoice) {
                              return;
                            }
                            final selected = providers
                                .where(
                                  (provider) => provider.id == selection.id,
                                )
                                .firstOrNull;
                            _saveVoiceConfig(
                              _voiceConfig.copyWith(
                                ttsMode: selection.mode,
                                speechSynthesisProviderId: selected?.id,
                                speechSynthesisVoiceId:
                                    selected?.id == synthesizer?.id
                                    ? null
                                    : selected?.voices.firstOrNull?.id ?? '',
                              ),
                            );
                          },
                  ),
                ),
                if (voice != null)
                  ClawBotSettingsTile(
                    icon: LucideIcons.audioWaveform,
                    title: 'Voice',
                    translateText: false,
                    trailing: ClawBotSettingsDropdown<String>(
                      dropdownKey: const Key('scene-voice-synthesis-voice'),
                      value: voice.id,
                      selectedLabel: voice.englishLabel,
                      options: [
                        for (final option in voices)
                          ClawBotSettingsOption(
                            value: option.id,
                            label: option.englishLabel,
                          ),
                      ],
                      onChanged: _savingVoice
                          ? null
                          : (id) {
                              if (id != null) {
                                _saveVoiceConfig(
                                  _voiceConfig.copyWith(
                                    speechSynthesisVoiceId: id,
                                  ),
                                );
                              }
                            },
                    ),
                  ),
                ClawBotSettingsTile(
                  icon: LucideIcons.headphones,
                  title: 'Read replies aloud automatically',
                  subtitle: bound
                      ? null
                      : 'Configure a synthesis service first',
                  translateText: false,
                  trailing: ClawBotSettingsSwitch(
                    key: const Key('scene-voice-autoplay-switch'),
                    value: _voiceConfig.autoPlay,
                    enabled: bound && !_savingVoice,
                    onToggle: (value) => _saveVoiceConfig(
                      _voiceConfig.copyWith(autoPlay: value),
                    ),
                  ),
                ),
              ],
            ),
            if (missingKey) ...[
              const SizedBox(height: 14),
              ClawBotSettingsGroup(
                dividerIndent: 54,
                children: [
                  ClawBotSettingsTile(
                    icon: LucideIcons.keyRound,
                    iconColor: context.clawbotPalette.brandPrimary,
                    title: 'Set up a model provider API key',
                    subtitle: 'Speech features reuse your configured provider key',
                    translateText: false,
                    showChevron: true,
                    onTap: () async {
                      await context.push('/home/model_provider_setting');
                      if (mounted) await _loadData(showLoading: false);
                    },
                  ),
                ],
              ),
            ],
          ],
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: _pageBackground,
      appBar: CommonAppBar(
        title: context.l10n.settingsSceneModelTitle,
        primary: true,
      ),
      body: ClawBotContentWidth(
        child: SafeArea(
          top: false,
          bottom: false,
          child: _isLoading
              ? const Center(child: CircularProgressIndicator())
              : ListView(
                  padding: edgeToEdgeScrollPadding(
                    context,
                    const EdgeInsets.fromLTRB(22, 12, 22, 24),
                  ),
                  children: [
                    SettingsSectionTitle(
                      label: context.l10n.sceneModelMapping,
                      subtitle: context.l10n.sceneModelMappingDesc,
                    ),
                    _buildCard(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            context.trLegacy(
                              'Select the enabled model used for each scene; model acquisition and start-stop are managed in the Model Provider.',
                            ),
                            style: TextStyle(
                              color: _secondaryTextColor,
                              fontSize: 12,
                              height: 1.5,
                              fontFamily: AppTextStyles.fontFamily,
                              fontFamilyFallback: AppTextStyles.fontFamilyFallback,
                            ),
                          ),
                          const SizedBox(height: 12),
                          if (_orderedCatalog.isEmpty)
                            Padding(
                              padding: EdgeInsets.symmetric(vertical: 12),
                              child: Text(
                                context.l10n.sceneModelNoScenes,
                                style: TextStyle(
                                  color: _secondaryTextColor,
                                  fontSize: 12,
                                  fontFamily: AppTextStyles.fontFamily,
                                  fontFamilyFallback: AppTextStyles.fontFamilyFallback,
                                ),
                              ),
                            )
                          else
                            ListView.separated(
                              physics: const NeverScrollableScrollPhysics(),
                              shrinkWrap: true,
                              itemCount: _orderedCatalog.length,
                              itemBuilder: (context, index) {
                                final scene = _orderedCatalog[index];
                                return _buildSceneRow(scene);
                              },
                              separatorBuilder: (_, _) => Divider(
                                height: 20,
                                thickness: 0.6,
                                color: context.clawbotPalette.borderSubtle
                                    .withValues(alpha: 0.9),
                              ),
                            ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 22),
                    SettingsSectionTitle(label: context.trLegacy('Voice-ability')),
                    _buildVoiceSection(),
                  ],
                ),
        ),
      ),
    );
  }
}
