import { requireNativeModule } from 'expo-modules-core';
import type { PlayGamesNativeModule } from './PlayGames.types';

export default requireNativeModule<PlayGamesNativeModule>('PlayGames');
