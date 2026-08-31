package org.behemehal.playgames

import android.app.Activity
import android.util.Log
import com.google.android.gms.games.AuthenticationResult
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import expo.modules.kotlin.Promise
import expo.modules.kotlin.exception.CodedException
import expo.modules.kotlin.functions.Queues
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/**
 * Google Play Games Services — React Native / Expo koprusu (Android).
 *
 * ── TASARIM ─────────────────────────────────────────────────────────────────
 * Her fonksiyon `Promise` dondurur ve HICBIRI cagiran tarafi cokertmez. Play
 * Games kullanicinin cihazina, hesabina ve Play Console kurulumuna bagli;
 * bunlarin herhangi biri eksikse dogru davranis "hata dondur", "coke" degil.
 * Oyun, basarimlar calismasa da oynanabilir kalmali.
 *
 * ── SESSIZ GIRIS ────────────────────────────────────────────────────────────
 * PGS v2'de acik bir "giris yap" dugmesi GEREKMEZ: `PlayGamesSdk.initialize()`
 * cagrildiktan sonra SDK uygulama on plana gelince kendiliginden oturum acmayi
 * dener. `signIn()` yalnizca o sessiz deneme basarisiz olduysa (kullanici
 * reddetmisse) elle cagrilmak icindir.
 */
private const val TAG = "PlayGames"

/**
 * PLAY GAMES ARAYUZLERI `startActivityForResult` ILE BASLATILMAK ZORUNDA.
 *
 * `startActivity` ile acilirsa ekran bir an baslar, Google'in kendi kodu
 * durumu farkeder ve aninda kapanir. Logcat'te aciklamasi da var:
 *
 *   E PlayGamesServices[InGameUiChimeraActivity]:
 *     Client UI activities must be started with startActivityForResult
 *
 * Disardan bakan icin bu "dugmeye basiyorum hicbir sey olmuyor" demektir —
 * hicbir istisna atilmadigi icin hata da yakalanmaz. Sonucu KULLANMIYORUZ;
 * yalnizca bu sart yuzunden istek kodu veriyoruz.
 */
private const val RC_ACHIEVEMENTS = 9801
private const val RC_LEADERBOARD = 9802
private const val RC_ALL_LEADERBOARDS = 9803

class PlayGamesModule : Module() {

  /** `initialize` yalnizca BIR kez cagrilmali; tekrar cagirmak gereksiz is. */
  private var initialized = false

  private val activity: Activity
    get() = appContext.activityProvider?.currentActivity
      ?: throw CodedException("ERR_NO_ACTIVITY", "Etkin bir Activity yok (uygulama arka planda olabilir).", null)

  /**
   * Hatayi LOGCAT'e de yazar.
   *
   * JS sarmalayicisi hatalari bilerek yutuyor (oyun basarimlar yuzunden
   * cokmemeli). Ama o zaman native taraf da sessiz kalirsa hicbir sey
   * teshis edilemez — "dugmeye basiyorum, hicbir sey olmuyor" hatasi
   * tam olarak boyle dogdu. Artik sebep her zaman logcat'te.
   */
  private fun rejectLogged(promise: Promise, e: CodedException) {
    Log.e(TAG, "${e.code}: ${e.message}", e)
    promise.reject(e)
  }

  private fun ensureInit() {
    if (initialized) return
    val ctx = appContext.reactContext
      ?: throw CodedException("ERR_NO_CONTEXT", "React context hazir degil.", null)
    PlayGamesSdk.initialize(ctx)
    initialized = true
  }

  override fun definition() = ModuleDefinition {
    Name("PlayGames")

    /**
     * SDK'yi hazirlar. Sessiz giris denemesini de bu tetikler, bu yuzden
     * uygulama acilisinda bir kez cagirmak mantiklidir.
     */
    AsyncFunction("initialize") { promise: Promise ->
      try {
        ensureInit()
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_INIT", e.message ?: "initialize basarisiz", e))
      }
    }

    /** Oyuncu su anda oturum acmis mi? */
    AsyncFunction("isAuthenticated") { promise: Promise ->
      try {
        ensureInit()
        PlayGames.getGamesSignInClient(activity).isAuthenticated
          .addOnCompleteListener { task ->
            val ok = task.isSuccessful && task.result?.isAuthenticated == true
            promise.resolve(ok)
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_AUTH_CHECK", e.message ?: "isAuthenticated basarisiz", e))
      }
    }

    /**
     * ELLE giris. Sessiz deneme basarisiz olduysa kullanabilirsin.
     * Kullanici reddederse `false` doner — bu bir HATA DEGIL, bir karardir.
     */
    AsyncFunction("signIn") { promise: Promise ->
      try {
        ensureInit()
        PlayGames.getGamesSignInClient(activity).signIn()
          .addOnCompleteListener { task ->
            val res: AuthenticationResult? = task.result
            promise.resolve(task.isSuccessful && res?.isAuthenticated == true)
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_SIGN_IN", e.message ?: "signIn basarisiz", e))
      }
    }

    /** Oyuncu kimligi ve gorunen adi. Oturum yoksa `null`. */
    AsyncFunction("getPlayer") { promise: Promise ->
      try {
        ensureInit()
        PlayGames.getPlayersClient(activity).currentPlayer
          .addOnCompleteListener { task ->
            val p = task.result
            if (!task.isSuccessful || p == null) {
              promise.resolve(null)
            } else {
              promise.resolve(mapOf("id" to p.playerId, "displayName" to p.displayName))
            }
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_PLAYER", e.message ?: "getPlayer basarisiz", e))
      }
    }

    // ── BASARIMLAR ───────────────────────────────────────────────────────────

    /**
     * Basarimi acar. `id`, Play Console'da uretilen basarim kimligidir
     * (gorunen ad DEGIL) — genelde "CgkI..." ile baslar.
     */
    AsyncFunction("unlockAchievement") { id: String, promise: Promise ->
      try {
        ensureInit()
        PlayGames.getAchievementsClient(activity).unlock(id)
        // `unlock` void doner; SDK cevrimdisiysa kuyruga alir ve sonra gonderir.
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_UNLOCK", e.message ?: "unlock basarisiz", e))
      }
    }

    /** ADIMLI basarimi ilerletir (Play Console'da "incremental" olmali). */
    AsyncFunction("incrementAchievement") { id: String, steps: Int, promise: Promise ->
      try {
        ensureInit()
        PlayGames.getAchievementsClient(activity).increment(id, steps)
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_INCREMENT", e.message ?: "increment basarisiz", e))
      }
    }

    /**
     * ADIMLI basarimin ilerlemesini MUTLAK olarak ayarlar.
     *
     * `increment` ile farki kritik: increment MEVCUT degere ekler, dolayisiyla
     * oyun durumundan TURETILEN bir sayac icin yanlistir — ayni bolumu ikinci
     * kez kazanan oyuncuda sayac sisirilir. `setSteps` ise "su an tam olarak
     * bu kadar" der, yani cagirmak IDEMPOTENTtir: her acilista guvenle
     * yeniden gonderilebilir.
     *
     * PGS mevcut degerden KUCUK bir adim sayisini yok sayar; ilerleme geri
     * gitmez.
     */
    AsyncFunction("setStepsAchievement") { id: String, steps: Int, promise: Promise ->
      try {
        ensureInit()
        PlayGames.getAchievementsClient(activity).setSteps(id, steps)
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_SET_STEPS", e.message ?: "setSteps basarisiz", e))
      }
    }

    /** GIZLI basarimi gorunur yapar (ama acmaz). */
    AsyncFunction("revealAchievement") { id: String, promise: Promise ->
      try {
        ensureInit()
        PlayGames.getAchievementsClient(activity).reveal(id)
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_REVEAL", e.message ?: "reveal basarisiz", e))
      }
    }

    /** Google'in hazir basarim ekranini acar. */
    AsyncFunction("showAchievements") { promise: Promise ->
      try {
        ensureInit()
        val act = activity
        PlayGames.getAchievementsClient(act).achievementsIntent
          .addOnSuccessListener { intent ->
            act.startActivityForResult(intent, RC_ACHIEVEMENTS)
            promise.resolve(true)
          }
          .addOnFailureListener { e ->
            rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Basarim ekrani acilamadi", e))
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Basarim ekrani acilamadi", e))
      }
    }.runOnQueue(Queues.MAIN)

    // ── LIDER TABLOLARI ──────────────────────────────────────────────────────

    /**
     * Skor gonderir. PGS skoru DAIMA Long'dur; sure tabanli tablolarda
     * milisaniye, puan tabanlilarda ham puan beklenir.
     */
    AsyncFunction("submitScore") { leaderboardId: String, score: Double, promise: Promise ->
      try {
        ensureInit()
        PlayGames.getLeaderboardsClient(activity).submitScore(leaderboardId, score.toLong())
        promise.resolve(true)
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_SUBMIT", e.message ?: "submitScore basarisiz", e))
      }
    }

    /** Tek bir lider tablosunu acar. */
    AsyncFunction("showLeaderboard") { leaderboardId: String, promise: Promise ->
      try {
        ensureInit()
        val act = activity
        PlayGames.getLeaderboardsClient(act).getLeaderboardIntent(leaderboardId)
          .addOnSuccessListener { intent ->
            act.startActivityForResult(intent, RC_LEADERBOARD)
            promise.resolve(true)
          }
          .addOnFailureListener { e ->
            rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Lider tablosu acilamadi", e))
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Lider tablosu acilamadi", e))
      }
    }.runOnQueue(Queues.MAIN)

    /** Tum lider tablolarini listeleyen ekrani acar. */
    AsyncFunction("showAllLeaderboards") { promise: Promise ->
      try {
        ensureInit()
        val act = activity
        PlayGames.getLeaderboardsClient(act).allLeaderboardsIntent
          .addOnSuccessListener { intent ->
            act.startActivityForResult(intent, RC_ALL_LEADERBOARDS)
            promise.resolve(true)
          }
          .addOnFailureListener { e ->
            rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Lider tablolari acilamadi", e))
          }
      } catch (e: Throwable) {
        rejectLogged(promise, CodedException("ERR_UI", e.message ?: "Lider tablolari acilamadi", e))
      }
    }.runOnQueue(Queues.MAIN)
  }
}
