/**
 * react-native-play-games — Google Play Games Services (Android).
 *
 * ── NEDEN HER SEY SESSIZCE BASARISIZ OLUR ───────────────────────────────────
 * Play Games sunlarin HEPSINE baglidir: cihazda Play Services olmasi, oyuncunun
 * bir Google hesabiyla giris yapmasi, gelistiricinin Play Console'da bir Games
 * Services projesi kurmus olmasi ve uygulamanin dogru sertifikayla imzalanmasi.
 * Bunlardan biri eksikse basarim acmak BASARISIZ olur — ve bu, oyunun
 * oynanmasini engellememeli.
 *
 * Bu yuzden buradaki HER fonksiyon `boolean` doner ve asla firlatmaz. `false`
 * "olmadi" demektir; cagiran taraf isterse yok sayar. Oyun mantigini asla
 * basarimlarin basarisina baglamayin.
 *
 * ── SESSIZ GIRIS ────────────────────────────────────────────────────────────
 * PGS v2'de giris dugmesi GEREKMEZ. `initialize()` cagirin; SDK oturum acmayi
 * kendisi dener. `signIn()` yalnizca kullanici daha once reddettiyse islevlidir.
 */
import Native from './PlayGamesModule';
import type { PlayGamesPlayer } from './PlayGames.types';

export type { PlayGamesPlayer } from './PlayGames.types';

/** Modul yerel tarafta var mi? (iOS/web'de ya da eski bir build'de yok.) */
let native: typeof Native | null = null;
try {
  native = Native;
} catch {
  native = null;
}

/** Hata firlatmayan sarmalayici: sorun cikarsa `fallback` doner. */
async function safe<T>(fn: () => Promise<T>, fallback: T): Promise<T> {
  if (!native) return fallback;
  try {
    return await fn();
  } catch {
    return fallback;
  }
}

/**
 * Play Games bu cihazda KULLANILABILIR mi?
 * `false` ise arayuzde basarim/lider tablosu dugmelerini hic gostermeyin.
 */
export function isAvailable(): boolean {
  return native !== null;
}

/**
 * SDK'yi hazirlar ve sessiz giris denemesini tetikler.
 * Uygulama acilisinda bir kez cagirmak yeterli; tekrar cagirmak zararsizdir.
 */
export function initialize(): Promise<boolean> {
  return safe(() => native!.initialize(), false);
}

/** Oyuncu su anda oturum acmis mi? */
export function isAuthenticated(): Promise<boolean> {
  return safe(() => native!.isAuthenticated(), false);
}

/**
 * ELLE giris. Sessiz giris basarisiz olduysa (kullanici reddetmisse) ise yarar.
 * Kullanici yine reddederse `false` doner — bu bir hata degil, bir karardir.
 */
export function signIn(): Promise<boolean> {
  return safe(() => native!.signIn(), false);
}

/** Oyuncu bilgisi; oturum yoksa `null`. */
export function getPlayer(): Promise<PlayGamesPlayer | null> {
  return safe(() => native!.getPlayer(), null);
}

/**
 * Basarimi acar.
 *
 * `id` Play Console'un URETTIGI kimliktir (genelde `CgkI...`), gorunen ad
 * DEGIL. Cihaz cevrimdisiysa SDK istegi kuyruga alir ve sonra gonderir; yani
 * cevrimdisi acilan bir basarim kaybolmaz.
 */
export function unlockAchievement(id: string): Promise<boolean> {
  return safe(() => native!.unlockAchievement(id), false);
}

/**
 * ADIMLI basarimi `steps` kadar ilerletir.
 * Basarim Play Console'da "incremental" olarak tanimlanmis OLMALI; normal bir
 * basarimda bu cagri sessizce ise yaramaz.
 */
export function incrementAchievement(id: string, steps = 1): Promise<boolean> {
  return safe(() => native!.incrementAchievement(id, steps), false);
}

/**
 * ADIMLI basarimin ilerlemesini MUTLAK olarak ayarlar.
 *
 * Oyun durumundan TURETILEN sayaclar icin dogru primitive budur.
 * `incrementAchievement` mevcut degere EKLER; ayni bolumu tekrar kazanan
 * oyuncuda sayaci sisirir. `setStepsAchievement` "su an tam olarak bu kadar"
 * der, yani IDEMPOTENTtir — her acilista guvenle yeniden gonderilir.
 * PGS daha kucuk bir degeri yok sayar, ilerleme geri gitmez.
 */
export function setStepsAchievement(id: string, steps: number): Promise<boolean> {
  return safe(() => native!.setStepsAchievement(id, Math.max(0, Math.floor(steps))), false);
}

/** GIZLI basarimi gorunur yapar (acmadan). */
export function revealAchievement(id: string): Promise<boolean> {
  return safe(() => native!.revealAchievement(id), false);
}

/** Google'in hazir basarim ekranini acar. */
export function showAchievements(): Promise<boolean> {
  return safe(() => native!.showAchievements(), false);
}

/**
 * Skor gonderir.
 *
 * PGS skoru tam sayi olarak saklar. Sure tabanli tablolarda MILISANIYE,
 * puan tabanlilarda ham puan gonderin. Ondalikli bir deger verirseniz
 * yerel tarafta kirpilir.
 */
export function submitScore(leaderboardId: string, score: number): Promise<boolean> {
  return safe(() => native!.submitScore(leaderboardId, score), false);
}

/** Tek bir lider tablosunu acar. */
export function showLeaderboard(leaderboardId: string): Promise<boolean> {
  return safe(() => native!.showLeaderboard(leaderboardId), false);
}

/** Tum lider tablolarini acar. */
export function showAllLeaderboards(): Promise<boolean> {
  return safe(() => native!.showAllLeaderboards(), false);
}
