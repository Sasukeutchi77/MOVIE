# Guide Catalogue Dynamique & Base de Données — Faso.cinema

Ce guide explique comment alimenter **Faso.cinema** en nouveaux films, séries, saisons, épisodes et variantes vidéo (`480p`, `720p`, `1080p`) **sans modifier le code Kotlin ni recompiler l'application**.

---

## 1. Structure JSON attendue (`catalog_demo.json`)

Le jeu de données de démonstration se trouve dans `app/src/main/assets/catalog_demo.json`.  
Votre serveur JSON, bucket S3/GCS, Firebase Hosting ou API REST doit exposer un objet JSON au format suivant :

```json
{
  "catalogVersion": 2,
  "sourceName": "Mon Catalogue Production",
  "updatedAt": "2026-12-07T12:00:00Z",
  "items": [
    {
      "id": "film_ouaga_express",
      "creatorId": "studio_ouaga",
      "creatorName": "Ciné Faso Studios",
      "title": "Ouaga Express",
      "synopsis": "Course haletante au cœur de la capitale.",
      "section": "FILMS",
      "category": "Action",
      "genres": ["Action", "Thriller"],
      "releaseYear": 2026,
      "durationMinutes": 98,
      "maturityRating": "+12",
      "posterUrl": "https://cdn.exemple.com/posters/ouaga.jpg",
      "backdropUrl": "https://cdn.exemple.com/backdrops/ouaga.jpg",
      "videoUrl": "https://stream.mux.com/PLAYBACK_ID.m3u8",
      "trailerUrl": "https://stream.mux.com/TRAILER_ID.m3u8",
      "rating": 9.1,
      "featured": true,
      "variants": [
        { "quality": "480p", "url": "https://cdn.exemple.com/ouaga_480p.mp4", "estimatedSizeMb": 390, "format": "MP4" },
        { "quality": "720p", "url": "https://cdn.exemple.com/ouaga_720p.mp4", "estimatedSizeMb": 850, "format": "MP4" },
        { "quality": "1080p", "url": "https://cdn.exemple.com/ouaga_1080p.mp4", "estimatedSizeMb": 1650, "format": "MP4" }
      ]
    },
    {
      "id": "serie_les_gardiens",
      "creatorName": "Sya Pictures",
      "title": "Les Gardiens de Bobo",
      "synopsis": "Série dramatique en plusieurs saisons.",
      "section": "SERIES",
      "category": "Drame",
      "genres": ["Drame", "Policier"],
      "releaseYear": 2026,
      "durationMinutes": 45,
      "maturityRating": "+16",
      "posterUrl": "https://cdn.exemple.com/posters/gardiens.jpg",
      "seasons": [
        {
          "seasonNumber": 1,
          "title": "Saison 1",
          "episodes": [
            {
              "number": 1,
              "seasonNumber": 1,
              "title": "Épisode 1 : Le Départ",
              "durationMinutes": 45,
              "videoUrl": "https://stream.mux.com/EP1_PLAYBACK_ID.m3u8",
              "variants": [
                { "quality": "480p", "url": "https://stream.mux.com/EP1_PLAYBACK_ID/low.mp4", "estimatedSizeMb": 180, "format": "MP4" },
                { "quality": "720p", "url": "https://stream.mux.com/EP1_PLAYBACK_ID/medium.mp4", "estimatedSizeMb": 410, "format": "MP4" },
                { "quality": "1080p", "url": "https://stream.mux.com/EP1_PLAYBACK_ID/highest.mp4", "estimatedSizeMb": 820, "format": "MP4" }
              ]
            }
          ]
        }
      ]
    }
  ]
}
```

---

## 2. Brancher une vraie base de données (Firestore / API / CDN)

### Option A — Flux JSON distant (sans recompilation)
1. Hébergez votre fichier `catalog.json` généré depuis votre base (Cloud Function Firestore, Supabase Edge Function, GitHub Raw, Cloudflare R2, Firebase Hosting).
2. Dans l'application **Faso.cinema**, ouvrez l'onglet **Studio** → **Catalogue Dynamique (JSON / Base de données)**.
3. Collez l'URL `https://...` puis appuyez sur **Synchroniser URL**.
4. L'application charge le flux, affiche les skeletons pendant la requête, met en cache localement (Room) pour l'accès hors-ligne, et gère automatiquement les erreurs réseau.

### Option B — Collection Cloud Firestore + Endpoint JSON
Créez une collection Firestore `catalog_media` avec la structure ci-dessus et exposez une Cloud Function HTTP `GET /catalog.json` qui retourne `{ "catalogVersion": 2, "items": [...] }`. Cela permet :
- D'ajouter/modifier des titres en temps réel dans la console Firebase ou par script ;
- De ne nécessiter aucune mise à jour de l'APK côté utilisateurs.

---

## 3. Script d'ajout automatisé (`docs/push_catalog_item.py`)

Utilisez le script Python fourni dans `docs/push_catalog_item.py` pour :
1. Créer automatiquement un nouvel asset vidéo sur **Mux** (ou attacher des liens `.mp4` 480p/720p/1080p) ;
2. Ajouter l'entrée dans votre fichier `catalog.json` (ou l'envoyer vers votre API REST / Cloud Function).

Exemple d'exécution :
```bash
python3 docs/push_catalog_item.py \
  --catalog app/src/main/assets/catalog_demo.json \
  --title "L'Aube sur le Nakambé" \
  --section FILMS \
  --category Drame \
  --duration 96 \
  --video-480p "https://cdn.exemple.com/nakambe_480.mp4" \
  --video-720p "https://cdn.exemple.com/nakambe_720.mp4" \
  --video-1080p "https://cdn.exemple.com/nakambe_1080.mp4"
```
