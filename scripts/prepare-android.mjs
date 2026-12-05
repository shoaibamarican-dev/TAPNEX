import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const android = path.join(root, 'android');
const app = path.join(android, 'app');
const javaDir = path.join(app, 'src/main/java/com/nexo/editor');
const manifestPath = path.join(app, 'src/main/AndroidManifest.xml');
const gradlePath = path.join(app, 'build.gradle');

if (!fs.existsSync(manifestPath) || !fs.existsSync(gradlePath)) {
  throw new Error('Android platform is missing. Run `npx cap add android` first.');
}
fs.mkdirSync(javaDir, { recursive: true });
for (const name of ['MainActivity.java', 'NexoNativePlugin.java']) {
  fs.copyFileSync(path.join(root, 'native/android', name), path.join(javaDir, name));
}

let gradle = fs.readFileSync(gradlePath, 'utf8');
const dependencies = [
  "    implementation 'com.unity3d.ads-mediation:mediation-sdk:9.8.0'",
  "    implementation 'androidx.media3:media3-transformer:1.9.0'",
  "    implementation 'androidx.media3:media3-effect:1.9.0'"
];
if (!gradle.includes('com.unity3d.ads-mediation:mediation-sdk')) {
  const block = /dependencies\s*\{/m;
  if (!block.test(gradle)) throw new Error('Could not find app dependencies block in app/build.gradle.');
  gradle = gradle.replace(block, (m) => `${m}\n${dependencies.join('\n')}`);
}
fs.writeFileSync(gradlePath, gradle);

const variablesPath = path.join(android, 'variables.gradle');
if (fs.existsSync(variablesPath)) {
  let variables = fs.readFileSync(variablesPath, 'utf8');
  variables = variables.replace(/minSdkVersion\s*=\s*\d+/, 'minSdkVersion = 29');
  fs.writeFileSync(variablesPath, variables);
}

let manifest = fs.readFileSync(manifestPath, 'utf8');
const permissions = [
  '    <uses-permission android:name="android.permission.INTERNET" />',
  '    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />'
];
for (const permission of permissions) {
  const name = permission.match(/android:name="([^"]+)/)[1];
  if (!manifest.includes(name)) manifest = manifest.replace('<application', `${permission}\n\n    <application`);
}
manifest = manifest.replace(/android:label="[^"]*"/, 'android:label="Nexo Editor"');
if (!manifest.includes('android:roundIcon=')) manifest = manifest.replace(/android:icon="([^"]+)"/, 'android:icon="$1" android:roundIcon="@mipmap/ic_launcher_round"');
fs.writeFileSync(manifestPath, manifest);

const iconRoot = path.join(root, 'assets/android-icons');
const resRoot = path.join(app, 'src/main/res');
for (const folder of ['mipmap-mdpi', 'mipmap-hdpi', 'mipmap-xhdpi', 'mipmap-xxhdpi', 'mipmap-xxxhdpi']) {
  const target = path.join(resRoot, folder);
  fs.mkdirSync(target, { recursive: true });
  for (const file of ['ic_launcher.png', 'ic_launcher_round.png']) {
    fs.copyFileSync(path.join(iconRoot, folder, file), path.join(target, file));
  }
}
const adaptive = path.join(resRoot, 'mipmap-anydpi-v26');
fs.mkdirSync(adaptive, { recursive: true });
for (const folder of ['mipmap-mdpi', 'mipmap-hdpi', 'mipmap-xhdpi', 'mipmap-xxhdpi', 'mipmap-xxxhdpi']) {
  fs.copyFileSync(path.join(iconRoot, 'ic_launcher_foreground.png'), path.join(resRoot, folder, 'ic_launcher_foreground.png'));
}
const adaptiveXml = `<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@android:color/black" />\n    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n</adaptive-icon>\n`;
fs.writeFileSync(path.join(adaptive, 'ic_launcher.xml'), adaptiveXml);
fs.writeFileSync(path.join(adaptive, 'ic_launcher_round.xml'), adaptiveXml);

const stringsPath = path.join(app, 'src/main/res/values/strings.xml');
if (fs.existsSync(stringsPath)) {
  let strings = fs.readFileSync(stringsPath, 'utf8');
  if (/<string name="app_name">.*?<\/string>/.test(strings)) strings = strings.replace(/<string name="app_name">.*?<\/string>/, '<string name="app_name">Nexo Editor</string>');
  else strings = strings.replace('</resources>', '    <string name="app_name">Nexo Editor</string>\n</resources>');
  fs.writeFileSync(stringsPath, strings);
}
console.log('Prepared Nexo Editor native Android source, dependencies, permissions and launcher icon.');
