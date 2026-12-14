# Miss France — Soirée de Gala (Android)

Application Android native (Kotlin + Jetpack Compose + Material 3) dédiée aux soirées Miss France en famille ou entre amis.

## Fonctionnalités principales

- **Jury familial multi-membres** : sélection rapide de profil, avatars personnalisés via le sélecteur photo Android, ajout/suppression d'invités.
- **4 étapes officielles** : Tour 1 (31 candidates -> Top 12), Tour 2 (Top 12 -> Top 5), Tour 3 (Top 5 -> Podium ordonné), et Sacre final.
- **Notation & réactions en direct** : notes de 0 à 10 avec demi-point (`+0,5 pt`), reprise de note du Tour 1, réactions en direct (*Coup de Cœur*, *Éblouissante*, *Bad Buzz*) avec effets sonores et musique d'ouverture.
- **Pronostics & Régie TF1** : quotas stricts (12 puis 5), verrouillage/déverrouillage des choix, saisie des résultats officiels TF1 et calcul automatique des points et médailles humoristiques du jury.
- **Salon Cloud en Direct** : synchronisation temps réel entre appareils via Firebase Firestore et authentification Google (Credential Manager), avec sauvegarde locale DataStore.
- **Export & Gestion de promotion** : génération et partage du Palmarès en PDF, sauvegarde/restauration JSON de la soirée et de la promotion, import massif HTML/texte et mode simulation.
