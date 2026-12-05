import { Capacitor, registerPlugin } from '@capacitor/core';
import { App } from '@capacitor/app';

const NexoNative = registerPlugin('NexoNative');

window.NexoBridge = {
  plugin: NexoNative,
  isNative: Capacitor.isNativePlatform(),
  convertFileSrc: (path) => Capacitor.convertFileSrc(path)
};

if (Capacitor.isNativePlatform()) {
  App.addListener('backButton', () => {
    window.dispatchEvent(new Event('nexoBackButton'));
  });
}
window.dispatchEvent(new Event('nexoBridgeReady'));
