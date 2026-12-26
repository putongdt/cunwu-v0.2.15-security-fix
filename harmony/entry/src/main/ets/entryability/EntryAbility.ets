import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { window } from '@kit.ArkUI';
import { Store } from '../common/Store';

export default class EntryAbility extends UIAbility {
  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    hilog.info(0x0000, 'cunwu', 'EntryAbility onCreate');
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    Store.init(this.context).then(() => {
      windowStage.loadContent('pages/Index', () => {
        hilog.info(0x0000, 'cunwu', 'content loaded');
      });
    });
  }

  onWindowStageDestroy(): void {
    hilog.info(0x0000, 'cunwu', 'EntryAbility onWindowStageDestroy');
  }

  onDestroy(): void {
    hilog.info(0x0000, 'cunwu', 'EntryAbility onDestroy');
  }
}
