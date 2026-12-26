import 'package:flutter_riverpod/flutter_riverpod.dart';

enum SyncStatus {
  localOnly('Offline / Local'),
  synced('Synced'),
  pending('Pending'),
  failed('Failed');

  const SyncStatus(this.label);
  final String label;
}

final syncStatusProvider = StateProvider<SyncStatus>((ref) {
  return SyncStatus.localOnly;
});
