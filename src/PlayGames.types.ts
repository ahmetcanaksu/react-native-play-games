/** Oturum acmis oyuncu. */
export interface PlayGamesPlayer {
  /** Play Games oyuncu kimligi (kalici, hesaba bagli). */
  id: string;
  /** Oyuncunun kendi sectigi gorunen ad. */
  displayName: string;
}

/** Yerel modulun ham yuzeyi. Uygulamalar `index.ts`teki sarmalayiciyi kullanir. */
export interface PlayGamesNativeModule {
  initialize(): Promise<boolean>;
  isAuthenticated(): Promise<boolean>;
  signIn(): Promise<boolean>;
  getPlayer(): Promise<PlayGamesPlayer | null>;
  unlockAchievement(id: string): Promise<boolean>;
  incrementAchievement(id: string, steps: number): Promise<boolean>;
  setStepsAchievement(id: string, steps: number): Promise<boolean>;
  revealAchievement(id: string): Promise<boolean>;
  showAchievements(): Promise<boolean>;
  submitScore(leaderboardId: string, score: number): Promise<boolean>;
  showLeaderboard(leaderboardId: string): Promise<boolean>;
  showAllLeaderboards(): Promise<boolean>;
}
