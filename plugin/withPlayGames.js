/**
 * Expo config plugin — Play Games APP_ID'sini uygulamanin manifestine yazar.
 *
 * ── NEDEN PLUGIN ────────────────────────────────────────────────────────────
 * `com.google.android.gms.games.APP_ID` her uygulamaya OZELDIR, dolayisiyla
 * kutuphanenin kendi manifestine konamaz. Ustelik CNG/prebuild kullanan
 * projelerde `android/` klasoru her seferinde yeniden uretilir; elle yazilan
 * bir meta-data kalici olmaz.
 *
 * ── NEDEN STRING KAYNAGI ────────────────────────────────────────────────────
 * APP_ID sadece rakamlardan olusur (or. 123456789012). Manifest'e DUZ deger
 * olarak yazilirsa Android arac zinciri onu INTEGER sanir ve derleme
 * "Integer types not allowed" ile patlar. Bu yuzden once bir string kaynagi
 * (`game_services_project_id`) tanimlanir, meta-data ona referans verir.
 * Bu, resmi Google ornegindeki kalibin da aynisidir.
 *
 * ── APP_ID YANLIS/EKSIKSE ───────────────────────────────────────────────────
 * Play Games SDK'si uygulama acilisinda KENDINI COKERTIR ve logcat'e
 * "Missing application ID" yazar. Yani sessiz bir hata degil, aninda gorulur.
 */
/**
 * `expo/config-plugins` normal bir npm kurulumunda tuketen projenin
 * node_modules'undan cozulur. Ama kutuphane `file:`/`npm link` ile
 * baglandiginda symlink'in ICINDEN cozulmeye calisilir ve orada node_modules
 * olmadigi icin patlar. Yerel gelistirmeyi bozmamak icin `@expo/config-plugins`
 * paketine de dusuyoruz — ikisi ayni API'yi verir.
 */
function loadConfigPlugins() {
  try {
    return require('expo/config-plugins');
  } catch {
    return require('@expo/config-plugins');
  }
}
const { withAndroidManifest, withStringsXml, AndroidConfig } = loadConfigPlugins();

const META_NAME = 'com.google.android.gms.games.APP_ID';
const STRING_NAME = 'game_services_project_id';

module.exports = function withPlayGames(config, props = {}) {
  const appId = props.appId;
  if (!appId) {
    throw new Error(
      "react-native-play-games: `appId` zorunlu. Play Console -> Play Games Services -> " +
        "Configuration'daki PROJE KIMLIGINI (yalnizca rakamlar) verin.\n" +
        '  plugins: [["react-native-play-games", { appId: "123456789012" }]]',
    );
  }
  if (!/^\d+$/.test(String(appId))) {
    throw new Error(
      `react-native-play-games: \`appId\` yalnizca rakam olmali, "${appId}" verildi. ` +
        'Bu, OAuth istemci kimligi ya da paket adi DEGIL; Play Games proje kimligidir.',
    );
  }

  // 1) String kaynagi (bkz. yukarida "NEDEN STRING KAYNAGI").
  config = withStringsXml(config, (cfg) => {
    cfg.modResults = AndroidConfig.Strings.setStringItem(
      [{ _: String(appId), $: { name: STRING_NAME, translatable: 'false' } }],
      cfg.modResults,
    );
    return cfg;
  });

  // 2) <application> icine meta-data.
  config = withAndroidManifest(config, (cfg) => {
    const app = AndroidConfig.Manifest.getMainApplicationOrThrow(cfg.modResults);
    AndroidConfig.Manifest.addMetaDataItemToMainApplication(
      app,
      META_NAME,
      `@string/${STRING_NAME}`,
      'value',
    );
    return cfg;
  });

  return config;
};
