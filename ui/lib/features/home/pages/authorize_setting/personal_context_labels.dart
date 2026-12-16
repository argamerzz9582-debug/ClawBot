import 'package:flutter/material.dart';
import 'package:lucide_icons_flutter/lucide_icons.dart';

class PersonalContextLabel {
  const PersonalContextLabel(this.id, this.icon, this.label, this.detail);

  final String id;
  final IconData icon;
  final String label;
  final String detail;
}

const personalContextLabels = [
  PersonalContextLabel(
    'calendar_read',
    LucideIcons.calendar,
    'Read calendars',
    'Query calendars and events stored on this device.',
  ),
  PersonalContextLabel(
    'calendar_write',
    LucideIcons.calendar,
    'Manage calendar events',
    'Create, update or delete events at your request; also requires calendar read access.',
  ),
  PersonalContextLabel(
    'contacts_read',
    LucideIcons.users,
    'Read contacts',
    'Look up contacts, phone numbers, emails, organizations and addresses.',
  ),
  PersonalContextLabel(
    'contacts_write',
    LucideIcons.users,
    'Manage contacts',
    'Create, update or delete a selected contact at your request; also requires contact read access.',
  ),
  PersonalContextLabel(
    'notifications',
    LucideIcons.bell,
    'Read notifications and history',
    'Read current notifications and keep up to 7 days / 10,000 observed notifications locally. Separate from receiving ClawBot notifications.',
  ),
  PersonalContextLabel(
    'app_usage',
    LucideIcons.clock,
    'App usage',
    'Query recently opened apps and system usage statistics.',
  ),
  PersonalContextLabel(
    'location',
    LucideIcons.mapPin,
    'Location',
    'Request one location fix when needed. Approximate location works; no continuous tracking.',
  ),
  PersonalContextLabel(
    'background_location',
    LucideIcons.mapPin,
    'Location in the background',
    'First allow location, then choose “Allow all the time” in system settings for on-demand background queries.',
  ),
  PersonalContextLabel(
    'media_visual',
    LucideIcons.image,
    'Photos and videos',
    'Query names and dates, including selected-only access. File contents are read only when needed.',
  ),
  PersonalContextLabel(
    'media_audio',
    LucideIcons.music,
    'Audio files',
    'Find audio files by name, type and date.',
  ),
  PersonalContextLabel(
    'documents',
    LucideIcons.folder,
    'Selected files and folders',
    'Select documents or folders in the system picker. You can remove the grants here.',
  ),
  PersonalContextLabel(
    'sms',
    LucideIcons.messageSquare,
    'Read SMS',
    'Query SMS without sending messages. Permission availability depends on the system and installer.',
  ),
  PersonalContextLabel(
    'call_log',
    LucideIcons.phone,
    'Read call history',
    'Query phone numbers, call times and duration. Availability depends on the system and installer.',
  ),
  PersonalContextLabel(
    'environment',
    LucideIcons.smartphone,
    'Device environment',
    'Read battery, charging, network type, screen state and audio output without extra permissions.',
  ),
];
