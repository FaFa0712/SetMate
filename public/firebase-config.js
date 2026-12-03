// =====================================================================
// FIREBASE PROJECT SETTINGS
// Replace this with the config from: Firebase console > Project settings >
// General > Your apps > Web app > "SDK setup and configuration" > Config.
// These values are public identifiers, not passwords; the security rules in
// firestore.rules are what keep each person's data private.
//
// While projectId starts with "demo-", the app talks to the local Firebase
// emulators instead (see README: "Run it on your computer").
// =====================================================================
export const firebaseConfig = {
  apiKey: 'AIzaSyDaaxNHpk_9QtJTyq96kCBsL66wMPODz4c',
  authDomain: 'gimmy-f54af.firebaseapp.com',
  projectId: 'gimmy-f54af',
  storageBucket: 'gimmy-f54af.firebasestorage.app',
  messagingSenderId: '446385089147',
  appId: '1:446385089147:web:8ba99be0a94a34882b50de',
};
// To test against the local emulators instead, temporarily use:
// export const firebaseConfig = { apiKey: 'demo-key', authDomain: 'demo-gimmy.firebaseapp.com', projectId: 'demo-gimmy', appId: 'demo-app' };
