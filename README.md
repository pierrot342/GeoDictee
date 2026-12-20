# GéoDictée — prototype 0.1.0

## Objectif
Méthode de saisie vocale Android séparée de QField/Clino. Elle affiche un microphone dans le champ texte actif, en remplacement temporaire du clavier habituel. Le texte dicté peut être relu, puis inséré au curseur du champ ouvert. Les observations restent des phrases libres, pas des commandes vocales limitées au dictionnaire.

## État de cette livraison
Projet source Java/Android, **non compilé en APK et non testé sur tablette**. Une configuration Gradle et une action GitHub Actions sont fournies. L'environnement de préparation ne dispose pas du SDK Android ni de Gradle : la première compilation et les essais réels restent nécessaires.

## Vocabulaire
- Français : 6 110 entrées distinctes.
- Anglais : 3 968 entrées distinctes.
- Les entrées comprennent des mots, expressions, variantes, noms de genres fossiles, catégories minérales et sigles de terrain. Il ne s'agit pas de 6 110 lemmes indépendants ni de 999 espèces minérales validées par l'IMA.
- Les ressources sont intégrées sous forme de TSV UTF-8 dans app/src/main/assets/fr.tsv et en.tsv. Le corpus a été compilé à partir de références terminologiques consultées sur Internet et complété manuellement. Dédoublonnage insensible à la casse. Les noms de minéraux rares et les termes historiques n'ont pas été vérifiés individuellement dans une nomenclature officielle.
- Le moteur Android accepte de demander une préférence de reconnaissance via EXTRA_BIASING_STRINGS à partir d'Android 13. Le prototype envoie une liste de **220 termes au plus** par reconnaissance, privilégiant le socle terrain et le thème sélectionné. Les autres entrées demeurent disponibles dans les fichiers. Le service peut ignorer les préférences : il ne s'agit pas d'un dictionnaire vocal intégral entraîné ni d'une garantie que le mot rare sera reconnu.
- Aucune correction automatique destructrice de mots courants ; le texte reste libre, les alternatives éventuellement proposées par le moteur sont sélectionnables.
- FR-FR / EN-GB. Le choix EN-GB peut être changé vers EN-US dans GeoImeService.java après les tests.

## Compilation (environnement Android)
Avec JDK 17, SDK Android 35, outils de compilation 35.0.0, Gradle 8.10.2 :
    gradle --no-daemon :app:assembleDebug
Le futur APK de test se trouvera sous app/build/outputs/apk/debug/app-debug.apk.
Un workflow GitHub Actions est fourni : dans un dépôt privé neuf, pousser TOUT le contenu du dossier GeoDictee à la racine du dépôt, puis lancer Build GeoDictee APK (Actions). Le workflow crée un artefact GeoDictee-debug. Aucun dépôt n'a été créé ou modifié ici.

## Installation après compilation réussie
1. Télécharger l'APK produit et l'installer sur la tablette ; suivre les contrôles de sécurité Android.
2. Ouvrir GéoDictée, autoriser le microphone et activer la méthode de saisie dans Android.
3. Dans QField/Clino, toucher un champ d'observation texte, puis sélectionner GéoDictée via le sélecteur de clavier Android. La touche Clavier permet de revenir au clavier Samsung/Gboard.
4. Choisir FR/EN et une spécialité. Appuyer sur Dicter, parler normalement, puis vérifier/insérer.
5. Le mode hors ligne est sélectionné par défaut. Si le service local n'existe pas, le prototype le signale sans passer silencieusement en ligne. Le bouton Modèle demande si possible le téléchargement du modèle Android. Tester avec le réseau désactivé.
6. Le mode en ligne est facultatif : le service de reconnaissance Android peut transmettre l'audio au fournisseur du moteur. L'application elle-même ne conserve ni les enregistrements ni les observations.

## Protocole de validation sur tablette
Tester d'abord la phrase « Roche métamorphique à foliation légèrement effacée, présence d'yeux de feldspath, de biotite et de grenats almandins. Une diaclase recoupe la schistosité. » puis « Micaschiste à disthène et staurotide, boudinage marqué et linéation d'étirement. » En anglais : « Weakly foliated gneiss with feldspar augen, biotite and almandine garnet. A joint cuts the foliation. » Comparer à la dictée Samsung sur le même champ. Vérifier la ponctuation, la reconnaissance du terme seul « diaclase », l'insertion au curseur, les pauses, les accents et l'utilisation en mode avion. Vérifier que le service n'est jamais actif dans un champ mot de passe.

## Pistes pour production
Si les premiers tests montrent que la spécialisation ou le mode hors connexion natif sont insuffisants, envisager un moteur de reconnaissance embarqué avec un vrai biais lexical/contextuel, puis une adaptation de domaine et un jeu de référence de phrases de terrain. Ne pas utiliser une grammaire fermée limitée aux mots du lexique : elle casserait la dictée libre. Mesurer aussi le taux d'erreurs sur les termes géologiques, indépendamment des mots ordinaires.

## Références de terminologie et documentation
- BRGM, lexique lithologique : https://infoterre.brgm.fr/page/lexique-lithologie
- BRGM, familles de roches : https://siges.brgm-rec.fr/fr/mon-territoire/national/differentes-roches-de-terre
- Géol-Alp, lexique et tectonique : https://www.geol-alp.uiad.fr/0_accueil/lexique.html et https://www.geol-alp.uiad.fr/0_geol_gene/glossaire_tecto.html
- Géowiki, noms de minéraux et listes alphabétiques : https://www.geowiki.fr/index.php?title=Fiches_min%C3%A9raux et https://www.geowiki.fr/index.php?title=Liste_des_min%C3%A9raux_(lettre_A) (lettres suivantes consultées de la même façon).
- Wiktionnaire, catégories lexicales de géologie/minéralogie (CC BY-SA, vocabulaire de référence) : https://fr.wiktionary.org/wiki/Cat%C3%A9gorie:Lexique_en_fran%C3%A7ais_de_la_g%C3%A9ologie ; https://fr.wiktionary.org/wiki/Cat%C3%A9gorie:Min%C3%A9raux_en_fran%C3%A7ais
- ICS, Charte chronostratigraphique internationale, juin 2023 : https://www.geolval.fr/images/Geoval/documentation/echelle-strati/ChronostratChart2023-06French.pdf
- Eaufrance, glossaire hydrogéologie : https://glossaire.eauetbiodiversite.fr/concept/hydrog%C3%A9ologie
- Android Developers, RecognizerIntent et SpeechRecognizer : https://developer.android.com/reference/android/speech/RecognizerIntent et https://developer.android.com/reference/android/speech/SpeechRecognizer

Les lexiques ne reproduisent pas les définitions de ces sources : ce sont des listes de termes scientifiques et de leurs expressions usuelles. La nomenclature et l'orthographe de chaque entrée spécialisée doivent encore être revues progressivement.
