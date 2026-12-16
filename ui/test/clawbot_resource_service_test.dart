import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ui/services/clawbot_resource_service.dart';
import 'package:ui/services/special_permission.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  const workspacePaths = ClawBotWorkspacePaths(
    rootPath: '/data/user/0/com.clawbot.ai/workspace',
    shellRootPath: '/workspace',
    internalRootPath: '/data/user/0/com.clawbot.ai/workspace/.clawbot',
  );

  setUpAll(() {
    ClawBotResourceService.debugSetWorkspacePaths(workspacePaths);
  });

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(spePermission, null);
  });

  test(
    'resolveUri maps clawbot workspace uri to shell path and preview metadata',
    () {
      final metadata = ClawBotResourceService.resolveUri(
        'clawbot://workspace/demo/output.png',
      );

      expect(metadata, isNotNull);
      expect(
        metadata!.path,
        '/data/user/0/com.clawbot.ai/workspace/demo/output.png',
      );
      expect(metadata.shellPath, '/workspace/demo/output.png');
      expect(metadata.previewKind, 'image');
      expect(metadata.embedKind, 'image');
      expect(metadata.inlineRenderable, isTrue);
    },
  );

  test('resolveUri maps clawbot public uri to storage path and shell path', () {
    final metadata = ClawBotResourceService.resolveUri(
      'clawbot://public/DCIM/Camera/demo.jpg',
    );

    expect(metadata, isNotNull);
    expect(metadata!.path, '/storage/DCIM/Camera/demo.jpg');
    expect(metadata.shellPath, '/storage/DCIM/Camera/demo.jpg');
    expect(
      ClawBotResourceService.resolveUriToPath(
        'clawbot://public/Music/demo.mp3',
      ),
      '/storage/Music/demo.mp3',
    );
    expect(
      ClawBotResourceService.resolveUriToShellPath(
        'clawbot://public/Music/demo.mp3',
      ),
      '/storage/Music/demo.mp3',
    );
    expect(
      ClawBotResourceService.shellPathForAndroidPath(
        '/sdcard/Download/demo.txt',
      ),
      '/sdcard/Download/demo.txt',
    );
    expect(
      ClawBotResourceService.androidPathForShellPath(
        '/sdcard/Download/demo.txt',
      ),
      '/sdcard/Download/demo.txt',
    );
  });

  test('describePath derives inline rendering hints from file extension', () {
    final audio = ClawBotResourceService.describePath(
      '/data/user/0/com.clawbot.ai/workspace/audio/demo.mp3',
    );
    final video = ClawBotResourceService.describePath(
      '/data/user/0/com.clawbot.ai/workspace/video/demo.mp4',
    );
    final office = ClawBotResourceService.describePath(
      '/data/user/0/com.clawbot.ai/workspace/docs/quarterly-report.docx',
    );
    final document = ClawBotResourceService.describePath(
      '/data/user/0/com.clawbot.ai/workspace/docs/spec.pdf',
    );
    final html = ClawBotResourceService.describePath(
      '/data/user/0/com.clawbot.ai/workspace/docs/report.html',
    );

    expect(audio.shellPath, '/workspace/audio/demo.mp3');
    expect(audio.embedKind, 'audio');
    expect(audio.inlineRenderable, isTrue);

    expect(video.shellPath, '/workspace/video/demo.mp4');
    expect(video.embedKind, 'video');
    expect(video.inlineRenderable, isTrue);

    expect(office.shellPath, '/workspace/docs/quarterly-report.docx');
    expect(office.previewKind, 'office_word');
    expect(
      office.mimeType,
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    );
    expect(office.embedKind, 'office');
    expect(office.inlineRenderable, isTrue);

    expect(document.shellPath, '/workspace/docs/spec.pdf');
    expect(document.embedKind, 'pdf');
    expect(document.inlineRenderable, isTrue);

    expect(html.shellPath, '/workspace/docs/report.html');
    expect(html.previewKind, 'html');
    expect(html.embedKind, 'html');
    expect(html.inlineRenderable, isTrue);
  });

  test(
    'ensureWorkspacePathsLoaded retries after an initial channel failure',
    () async {
      ClawBotResourceService.debugResetWorkspacePaths();
      var callCount = 0;
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(spePermission, (call) async {
            if (call.method != 'getWorkspacePathSnapshot') {
              return null;
            }
            callCount += 1;
            if (callCount == 1) {
              throw PlatformException(
                code: 'channel-unavailable',
                message: 'not ready',
              );
            }
            return <String, String>{
              'rootPath': '/data/user/0/com.clawbot.ai.debug/workspace',
              'shellRootPath': '/workspace',
              'internalRootPath':
                  '/data/user/0/com.clawbot.ai.debug/workspace/.clawbot',
            };
          });

      final initial = await ClawBotResourceService.ensureWorkspacePathsLoaded(
        forceRefresh: true,
      );
      expect(initial.rootPath, workspacePaths.rootPath);

      final retried = await ClawBotResourceService.ensureWorkspacePathsLoaded();
      expect(callCount, 2);
      expect(
        retried.rootPath,
        '/data/user/0/com.clawbot.ai.debug/workspace',
      );
      expect(
        ClawBotResourceService.androidPathForShellPath(
          '/workspace/docs/spec.pdf',
        ),
        '/data/user/0/com.clawbot.ai.debug/workspace/docs/spec.pdf',
      );
    },
  );
}
