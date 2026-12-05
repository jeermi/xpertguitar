package fr.xpert.guitar.practice

import fr.xpert.guitar.practice.ExerciseKind.CHANGES
import fr.xpert.guitar.practice.ExerciseKind.CHORD_CHECK
import fr.xpert.guitar.practice.ExerciseKind.NOTES
import fr.xpert.guitar.practice.ExerciseKind.RHYTHM
import fr.xpert.guitar.music.Phrase
import fr.xpert.guitar.music.tab

/**
 * Parcours de guitare : poser les premiers accords, les enchaîner,
 * puis gratter en rythme (noires, croches, rythmique pop), power chords étouffés,
 * styles (ballade 6/8, reggae, funk) et accords barrés.
 * Ensuite, en tablature : échauffements, main gauche, techniques (hammer-on, pull-off,
 * slide, bend, vibrato), gammes pour le solo, licks et solos simples sur accompagnement.
 */
object Exercises {
    /** Un exercice en tablature, jugé note par note. */
    private fun notes(
        id: String, level: Int, title: String, description: String, tip: String,
        phrase: Phrase, startBpm: Int, targetBpm: Int,
        backing: String? = null, scale: String? = null, rampStep: Int = 4,
    ) = Exercise(
        id, level, title, description, tip, NOTES, emptyList(), null, startBpm, targetBpm, rampStep,
        rampEveryBars = maxOf(4, phrase.bars), phrase = phrase, backing = backing, scaleId = scale,
    )

    private val quarters = rhythm(1, "DDDD")
    private val halfNotes = rhythm(2, "D...D...")
    private val wholeNote = rhythm(1, "D...")
    private val eighths = rhythm(2, "DUDUDUDU")
    private val downEighths = rhythm(2, "DDDDDDDD")
    private val pop = rhythm(2, "D.DU.UDU")
    private val popShort = rhythm(2, "D.DUD.DU")
    private val folk = rhythm(2, "D.D.DUDU")

    private val raw: List<Exercise> = listOf(
        // 1. Premiers accords
        Exercise(
            "acc-em-e", 1, "Mi mineur et Mi majeur",
            "Les deux accords les plus simples : pose les doigts, gratte, l'appli te dit si tout sonne juste.",
            "Appuie avec le bout des doigts, juste derrière la frette. Si une corde frise ou sonne étouffée, arrondis davantage les doigts.",
            CHORD_CHECK, grid("Em E"),
        ),
        Exercise(
            "acc-am-a", 1, "La mineur et La majeur",
            "Même principe, une corde plus haut. Ne gratte pas la grosse corde de Mi.",
            "Pour La majeur, les trois doigts se serrent sur la 2e case : laisse la corde de Mi aigu sonner sous ton annulaire.",
            CHORD_CHECK, grid("Am A"),
        ),
        Exercise(
            "acc-d-dm", 1, "Ré majeur et Ré mineur",
            "Quatre cordes seulement : on part de la corde de Ré.",
            "Vise la corde de Ré avec le médiator. Si tu touches les deux cordes graves, l'accord sonne « boueux ».",
            CHORD_CHECK, grid("D Dm"),
        ),
        Exercise(
            "acc-g-c", 1, "Sol majeur et Do majeur",
            "Les deux grands classiques des chansons.",
            "Pour Do, garde la corde de Sol à vide bien claire : le doigt de la corde de Ré ne doit pas la toucher.",
            CHORD_CHECK, grid("G C"),
        ),
        Exercise(
            "acc-tous", 1, "Les 7 accords de base",
            "Mi mineur, Mi, La mineur, La, Ré, Sol, Do à la suite.",
            "Regarde le diagramme, pose tous les doigts en même temps, puis gratte. Pas grave si c'est lent au début.",
            CHORD_CHECK, grid("Em E Am A D G C"),
        ),

        // 2. Enchaîner les accords
        Exercise(
            "chg-em-am", 2, "Changement Mi mineur ↔ La mineur",
            "Une minute pour passer de l'un à l'autre le plus de fois possible, en jouant juste.",
            "Les deux accords ont la même forme : déplace les deux doigts d'une corde vers l'aigu sans les décoller de plus d'un centimètre.",
            CHANGES, grid("Em Am"),
        ),
        Exercise(
            "chg-a-d", 2, "Changement La ↔ Ré",
            "Une minute de changements entre La et Ré.",
            "Prépare le doigt qui bouge le moins, il sert de pivot. Vise 30 changements justes en une minute.",
            CHANGES, grid("A D"),
        ),
        Exercise(
            "chg-g-c", 2, "Changement Sol ↔ Do",
            "Une minute de changements entre Sol et Do.",
            "L'annulaire et le majeur descendent ensemble d'une corde : pense « bloc » plutôt que doigt par doigt.",
            CHANGES, grid("G C"),
        ),
        Exercise(
            "chg-d-g", 2, "Changement Ré ↔ Sol",
            "Une minute de changements entre Ré et Sol.",
            "Le geste le plus long du débutant. Lève les doigts juste assez, et pose d'abord le doigt de la corde grave.",
            CHANGES, grid("D G"),
        ),
        Exercise(
            "chg-e-am", 2, "Changement Mi ↔ La mineur",
            "Même forme, une corde plus haut : l'un des plus beaux enchaînements.",
            "Garde la forme de la main identique et glisse tout le bloc d'une corde.",
            CHANGES, grid("E Am"),
        ),

        // 3. Gratter en rythme
        Exercise(
            "rq-em", 3, "Rondes sur Mi mineur",
            "Un seul coup vers le bas au début de chaque mesure, et on laisse sonner.",
            "Compte « 1, 2, 3, 4 » à voix haute et gratte sur le « 1 ». Laisse sonner jusqu'au bout de la mesure.",
            RHYTHM, grid("Em"), wholeNote, 60, 90,
        ),
        Exercise(
            "rq-em-am", 3, "Blanches : Mi mineur et La mineur",
            "Deux coups vers le bas par mesure, deux mesures par accord.",
            "Change d'accord pendant le temps 4 : la main gauche doit être prête pour le « 1 ».",
            RHYTHM, grid("Em:2 Am:2"), halfNotes, 60, 90,
        ),
        Exercise(
            "rq-noires-g-d", 3, "Noires : Sol et Ré",
            "Quatre coups vers le bas par mesure, un par temps.",
            "Le poignet fait le geste, pas le bras entier. Le médiator traverse les cordes sans s'y accrocher.",
            RHYTHM, grid("G:2 D:2"), quarters, 60, 100,
        ),
        Exercise(
            "rq-noires-4", 3, "Noires : Do, La mineur, Ré, Sol",
            "La grille d'une foule de chansons, un accord par mesure.",
            "Si un changement est trop dur, joue seulement les 3 premiers temps et utilise le 4e pour changer.",
            RHYTHM, grid("C Am D G"), quarters, 60, 100,
        ),

        // 4. Croches et aller-retour
        Exercise(
            "cr-em", 4, "Croches aller-retour sur Mi mineur",
            "Vers le bas sur les temps, vers le haut entre les temps : la main fait un aller-retour régulier.",
            "Compte « 1 et 2 et 3 et 4 et ». La main descend sur les chiffres, remonte sur les « et ». Remontée plus légère, sur les cordes aiguës.",
            RHYTHM, grid("Em"), eighths, 60, 100,
        ),
        Exercise(
            "cr-g-c", 4, "Croches : Sol et Do",
            "Aller-retour continu, deux mesures par accord.",
            "Le balancier ne s'arrête jamais, même pendant le changement d'accord : au pire, la dernière remontée se joue à vide.",
            RHYTHM, grid("G:2 C:2"), eighths, 60, 100,
        ),
        Exercise(
            "cr-am-dm-e", 4, "Croches : La mineur, Ré mineur, Mi",
            "Une grille mineure, un accord par mesure.",
            "Pour Ré mineur, vise les 4 cordes aiguës en descendant ; les remontées ne prennent que 3 ou 4 cordes de toute façon.",
            RHYTHM, grid("Am Dm Am E"), eighths, 60, 96,
        ),

        // 5. La rythmique pop
        Exercise(
            "pop-g-d-em-c", 5, "La rythmique pop : Sol, Ré, Mi mineur, Do",
            "Le grattage le plus joué au monde : bas, bas-haut, haut-bas-haut.",
            "La main fait toujours l'aller-retour en croches ; elle passe juste au-dessus des cordes sur les « trous » (temps 2 et 3).",
            RHYTHM, grid("G D Em C"), pop, 60, 100,
        ),
        Exercise(
            "pop-c-g-am-f", 5, "Rythmique pop : Do, Sol, La mineur, Fa",
            "La même rythmique sur la grille « I-V-VI-IV » en Do, avec le petit Fa.",
            "Le petit Fa : l'index couché sur les deux cordes aiguës. Ne gratte que les 4 cordes aiguës.",
            RHYTHM, grid("C G Am F"), pop, 60, 96,
        ),
        Exercise(
            "pop-folk-d-a", 5, "Rythmique folk : Ré, La, Sol",
            "Bas, bas, bas-haut, bas-haut : un grattage folk très entraînant.",
            "Accentue légèrement les temps 2 et 4 pour faire « danser » la rythmique.",
            RHYTHM, grid("D:2 A G"), folk, 64, 104,
        ),
        Exercise(
            "pop-short-am-c", 5, "Rythmique pop variée : La mineur, Do, Sol, Ré",
            "Bas, bas-haut, bas, bas-haut.",
            "Une variante plus régulière : très pratique pour accompagner une chanson qu'on chante.",
            RHYTHM, grid("Am C G D"), popShort, 64, 104,
        ),

        // 6. Power chords et palm mute
        Exercise(
            "pw-e5", 6, "Power chord Mi5 en croches",
            "Huit coups vers le bas par mesure sur Mi5, les trois cordes graves.",
            "Uniquement des coups vers le bas, petits et réguliers. Avec de la saturation, c'est la base du rock.",
            RHYTHM, grid("E5"), downEighths, 70, 130,
        ),
        Exercise(
            "pw-pm-e5-g5-a5", 6, "Palm mute : Mi5, Sol5, La5",
            "Croches étouffées avec la tranche de la main sur le chevalet, un accord par mesure.",
            "Pose la tranche de la main droite sur les cordes, tout contre le chevalet : le son devient sourd et percutant mais on entend encore la note.",
            RHYTHM, grid("E5 G5 A5 G5"), rhythm(2, "dddddddd"), 70, 130,
        ),
        Exercise(
            "pw-accents", 6, "Palm mute et accents",
            "Étouffé, sauf les coups accentués qu'on laisse sonner fort.",
            "Sur les accents, soulève la main du chevalet et frappe plus fort, puis reviens aussitôt étouffer.",
            RHYTHM, grid("E5:2 C5 D5"), rhythm(2, "DdddDdDd", accents = ">...>.>."), 70, 120,
        ),
        Exercise(
            "pw-punk", 6, "Punk : power chords qui bougent",
            "Croches vers le bas, la forme de power chord se déplace sur le manche.",
            "Garde la forme index-annulaire-auriculaire bloquée et déplace tout le bras. Relâche la pression pendant le déplacement.",
            RHYTHM, grid("F5 G5 A5-5 G5"), downEighths, 80, 150,
        ),

        // 7. Styles
        Exercise(
            "st-ballade-68", 7, "Ballade en 6/8 : Sol, Mi mineur, Do, Ré",
            "Deux temps par mesure, chacun divisé en trois : bas, bas-haut / bas, bas-haut.",
            "Compte « 1 2 3, 4 5 6 » et appuie le 1 et le 4. Ça balance comme une berceuse.",
            RHYTHM, grid("G Em C D"), rhythm(3, "D.DD.D", beatsPerBar = 2, accents = ">..>.."), 50, 76,
        ),
        Exercise(
            "st-reggae", 7, "Reggae : les contretemps",
            "On ne joue qu'entre les temps, des petits coups vers le haut, courts et secs.",
            "Joue sur les « et » et étouffe juste après avec la main gauche (relâche la pression sans quitter les cordes).",
            RHYTHM, grid("Am:2 D:2"), rhythm(2, ".U.U.U.U"), 70, 100,
        ),
        Exercise(
            "st-funk", 7, "Funk en doubles croches",
            "La main fait des doubles croches, la plupart étouffées ; seuls les accents sonnent.",
            "Le poignet est très souple et ne s'arrête jamais. Les coups étouffés donnent la pulsation, les accents la couleur.",
            RHYTHM, grid("E7"), rhythm(4, "DuduDuduDuduDudu", accents = ">...>.>.>...>.>."), 60, 96,
        ),
        Exercise(
            "st-blues-shuffle", 7, "Blues en 12/8 : Mi7, La7, Si7",
            "La grille de blues en 12 mesures, avec un balancement ternaire.",
            "Bas sur le temps, haut sur la 3e croche du triolet : « Taaa-ga Taaa-ga ».",
            RHYTHM, grid("E7:4 A7:2 E7:2 B7 A7 E7 B7"), rhythm(3, "D.UD.UD.UD.U"), 60, 96, rampEveryBars = 12,
        ),

        // 8. Accords barrés
        Exercise(
            "bar-f", 8, "Le barré de Fa",
            "L'accord qui fait peur : prends le temps de faire sonner chaque corde.",
            "Index bien droit, légèrement tourné sur sa tranche, coude près du corps. C'est le poids du bras qui appuie, pas seulement le pouce.",
            CHORD_CHECK, grid("F-barre Bm"),
        ),
        Exercise(
            "bar-chg-c-f", 8, "Changement Do ↔ Fa barré",
            "Une minute de changements entre Do et le grand Fa.",
            "Ne relâche pas tout entre les deux : l'index glisse vers la 1re case pendant que les autres doigts se replacent.",
            CHANGES, grid("C F-barre"),
        ),
        Exercise(
            "bar-pop-f-bm", 8, "Grille avec barrés : Ré, Si mineur, Sol, La",
            "La rythmique pop sur une grille avec Si mineur barré.",
            "Si le barré ne sonne pas parfaitement à tempo, garde le rythme quand même : la main droite ne s'arrête pas.",
            RHYTHM, grid("D Bm G A"), pop, 60, 96,
        ),
        Exercise(
            "bar-c-f-g", 8, "Do, Fa, Sol en barrés",
            "Le Fa et le Sol en barré forme de Mi, croches aller-retour.",
            "Fa et Sol ont la même forme : déplace la main de deux cases sans relâcher complètement.",
            RHYTHM, grid("C F-barre G-barre C"), eighths, 60, 96,
        ),

        // 0. Échauffement (à part : toujours ouvert, hors progression)
        notes(
            "ech-chroma-5", 0, "Échauffement doux en 5e case",
            "Quatre cases, un doigt par case (index en 5e, auriculaire en 8e), en montant puis en descendant les six cordes.",
            "Commence toujours tes séances par là. Main gauche détendue, pouce derrière le manche face au majeur. " +
                "Les doigts restent tout près des cordes, même quand ils ne jouent pas.",
            tab(2, "6:5 6:6 6:7 6:8 5:5 5:6 5:7 5:8 | 4:5 4:6 4:7 4:8 3:5 3:6 3:7 3:8 | 2:5 2:6 2:7 2:8 1:5 1:6 1:7 1:8 | " +
                "1:8 1:7 1:6 1:5 2:8 2:7 2:6 2:5 | 3:8 3:7 3:6 3:5 4:8 4:7 4:6 4:5 | 5:8 5:7 5:6 5:5 6:8 6:7 6:6 6:5"),
            50, 100,
        ),
        notes(
            "ech-chroma-1", 0, "Chromatique 1-2-3-4 en 1re case",
            "Le même exercice tout en bas du manche, là où les cases sont les plus larges : les doigts s'écartent davantage.",
            "Si l'écart fait mal, reviens en 5e case. Ne force jamais : l'écart vient avec les semaines. " +
                "Laisse le poignet un peu plus en avant, sous le manche.",
            tab(2, "6:1 6:2 6:3 6:4 5:1 5:2 5:3 5:4 | 4:1 4:2 4:3 4:4 3:1 3:2 3:3 3:4 | 2:1 2:2 2:3 2:4 1:1 1:2 1:3 1:4 | " +
                "1:4 1:3 1:2 1:1 2:4 2:3 2:2 2:1 | 3:4 3:3 3:2 3:1 4:4 4:3 4:2 4:1 | 5:4 5:3 5:2 5:1 6:4 6:3 6:2 6:1"),
            50, 100,
        ),
        notes(
            "ech-araignee", 0, "L'araignée",
            "Index et annulaire sur une corde, majeur et auriculaire sur la suivante, et on avance corde par corde : la main se « promène » comme une araignée.",
            "Ne bouge qu'un doigt à la fois, les autres restent posés ou juste au-dessus des cordes. " +
                "C'est lent et un peu déroutant au début : c'est justement ce qui rend les doigts indépendants.",
            tab(2, "6:5 5:7 6:6 5:8 5:5 4:7 5:6 4:8 | 4:5 3:7 4:6 3:8 3:5 2:7 3:6 2:8 | 2:5 1:7 2:6 1:8 1:5 2:7 1:6 2:8 | " +
                "2:5 3:7 2:6 3:8 3:5 4:7 3:6 4:8 | 4:5 5:7 4:6 5:8 5:5 6:7 5:6 6:8"),
            45, 90,
        ),
        notes(
            "ech-mediator", 0, "Médiator alterné : quatre notes par temps",
            "Échauffement de la main droite : chaque note est jouée quatre fois, en alternant bas-haut-bas-haut.",
            "Petits gestes du poignet, le médiator dépasse à peine des doigts. Bas sur le temps, haut entre les temps, " +
                "sans jamais faire deux fois le même sens d'affilée.",
            tab(4, "6:0 6:0 6:0 6:0 6:3 6:3 6:3 6:3 5:0 5:0 5:0 5:0 5:2 5:2 5:2 5:2 | " +
                "4:0 4:0 4:0 4:0 4:2 4:2 4:2 4:2 3:0 3:0 3:0 3:0 3:2 3:2 3:2 3:2"),
            50, 90,
        ),

        // 9. Main gauche : détente et placement
        Exercise(
            "mg-pression", 9, "Juste assez de pression",
            "Pose chaque accord, puis relâche les doigts jusqu'à ce que ça frise, et appuie à nouveau juste ce qu'il faut pour que ça sonne.",
            "La plupart des débutants appuient deux à trois fois trop fort : la main se fatigue et se crispe. " +
                "L'objectif est de trouver le minimum qui fait sonner l'accord.",
            CHORD_CHECK, grid("G C D Em"),
        ),
        Exercise(
            "mg-pivot-am-c", 9, "La mineur ↔ Do : le doigt pivot",
            "Une minute de changements. Index et majeur ne bougent pas : seul l'annulaire change de corde.",
            "Repère toujours les doigts communs à deux accords et laisse-les posés. Ici, seul l'annulaire voyage, de la corde de Sol à celle de La.",
            CHANGES, grid("Am C"),
        ),
        Exercise(
            "mg-pivot-c-f", 9, "Do ↔ petit Fa",
            "Une minute de changements. L'index reste sur la 1re case de la corde de Si.",
            "Garde l'index en appui comme un pivot, et pose les deux autres doigts en un seul geste.",
            CHANGES, grid("C F"),
        ),
        Exercise(
            "mg-em-g", 9, "Mi mineur ↔ Sol",
            "Une minute de changements entre deux accords qui sonnent bien ensemble.",
            "Détends la main entre les deux accords : relâche, déplace, pose. Le bras reste immobile.",
            CHANGES, grid("Em G"),
        ),
        Exercise(
            "mg-e-a", 9, "Mi ↔ La",
            "Une minute de changements : la forme change complètement.",
            "Visualise le prochain accord avant de bouger. Pose d'abord le doigt de la corde la plus grave.",
            CHANGES, grid("E A"),
        ),
        Exercise(
            "mg-temps-libre", 9, "Le 4e temps pour changer",
            "Trois coups par mesure : le 4e temps est libre pour changer d'accord tranquillement.",
            "Pendant le temps libre, décolle les doigts et forme le prochain accord en l'air, au-dessus des cordes, avant de le poser.",
            RHYTHM, grid("C Am F G"), rhythm(1, "DDD."), 50, 90,
        ),
        notes(
            "mg-1324", 9, "Doigts indépendants : 1-3-2-4",
            "Un doigt par case, mais dans le désordre : index, annulaire, majeur, auriculaire. Puis à l'envers en redescendant.",
            "Le doigt qui a joué reste posé tant que possible. Si l'annulaire et l'auriculaire « collent », ralentis : c'est normal, ils partagent un tendon.",
            tab(2, "6:5 6:7 6:6 6:8 5:5 5:7 5:6 5:8 | 4:5 4:7 4:6 4:8 3:5 3:7 3:6 3:8 | 2:5 2:7 2:6 2:8 1:5 1:7 1:6 1:8 | " +
                "1:8 1:6 1:7 1:5 2:8 2:6 2:7 2:5 | 3:8 3:6 3:7 3:5 4:8 4:6 4:7 4:5 | 5:8 5:6 5:7 5:5 6:8 6:6 6:7 6:5"),
            45, 90,
        ),
        notes(
            "mg-arpeges-1", 9, "Arpèges : Do, La mineur, Fa, Sol",
            "Pose l'accord, puis joue ses cordes une par une : l'appli vérifie que chaque note sonne.",
            "Garde l'accord posé pendant toute la mesure. Une note qui ne sonne pas = un doigt qui touche une corde voisine : arrondis-le.",
            tab(2, "5:3 4:2 3:0 2:1 1:0 2:1 3:0 4:2 | 5:0 4:2 3:2 2:1 1:0 2:1 3:2 4:2 | " +
                "4:3 3:2 2:1 1:1 2:1 3:2 4:3 3:2 | 6:3 5:2 4:0 3:0 2:0 1:3 2:0 3:0"),
            50, 90,
        ),
        notes(
            "mg-arpeges-2", 9, "Arpèges : Ré, La, Mi mineur, Mi",
            "Quatre autres accords en arpège, une mesure chacun.",
            "Entre Mi mineur et Mi, un seul doigt s'ajoute : l'index sur la 1re case de la corde de Sol.",
            tab(2, "4:0 3:2 2:3 1:2 2:3 3:2 4:0 3:2 | 5:0 4:2 3:2 2:2 1:0 2:2 3:2 4:2 | " +
                "6:0 5:2 4:2 3:0 2:0 1:0 2:0 3:0 | 6:0 5:2 4:2 3:1 2:0 1:0 2:0 3:1"),
            50, 90,
        ),

        // 10. Techniques
        notes(
            "tech-hammer", 10, "Hammer-on",
            "Joue la première note au médiator, puis frappe la case suivante avec un autre doigt sans regratter : la note sonne grâce au doigt seul.",
            "Frappe vite et fort avec le bout du doigt, juste derrière la frette, comme un petit marteau. " +
                "Les deux notes doivent avoir presque le même volume.",
            tab(2, "5:5 5:7h 4:5 4:7h 3:5 3:7h 2:5 2:8h | 1:5 1:8h 2:5 2:8h 3:5 3:7h 4:5 4:7h"),
            50, 100, scale = "penta-la-5",
        ),
        notes(
            "tech-pull", 10, "Pull-off",
            "Les deux doigts sont posés ; joue la note haute, puis retire le doigt en tirant légèrement la corde vers le bas : la note grave sonne.",
            "Ce n'est pas « lever » le doigt, c'est le tirer de côté pour pincer la corde. L'index reste bien appuyé sur la note du dessous.",
            tab(2, "1:8 1:5p 2:8 2:5p 3:7 3:5p 4:7 4:5p | 5:7 5:5p 4:7 4:5p 3:7 3:5p 2:8 2:5p"),
            50, 100, scale = "penta-la-5",
        ),
        notes(
            "tech-trille", 10, "Hammer et pull enchaînés",
            "Une note au médiator, puis hammer, pull, hammer, pull… sans regratter : c'est un trille.",
            "Garde l'index planté. Seul le doigt du haut bouge, et chaque note doit rester bien nette. Commence lentement.",
            tab(4, "3:5 3:7h 3:5p 3:7h 3:5p 3:7h 3:5p 3:7h 2:5 2:8h 2:5p 2:8h 2:5p 2:8h 2:5p 2:8h"),
            50, 90, scale = "penta-la-5",
        ),
        notes(
            "tech-slide", 10, "Slides",
            "Joue une note, puis glisse le même doigt jusqu'à la case suivante sans relâcher la pression : on entend la note d'arrivée sans regratter.",
            "Garde la même pression pendant toute la glissade, sinon le son s'arrête. Vise la case d'arrivée avec les yeux avant de partir.",
            tab(2, "4:5 - 4:7/ - 3:5 - 3:7/ - | 3:7 - 3:9/ - 3:7\\ - 3:5\\ -"),
            50, 90, scale = "penta-la-5",
        ),
        notes(
            "tech-bend", 10, "Bend d'un ton",
            "Écoute d'abord la note visée, puis pousse la corde vers le haut jusqu'à atteindre exactement la même hauteur.",
            "Bende avec l'annulaire, aidé du majeur et de l'index posés derrière lui sur la même corde. " +
                "C'est le poignet qui tourne (comme pour tourner une poignée de porte), pas seulement les doigts qui poussent.",
            tab(2, "2:5 - - - 3:7b - - - | 1:5 - - - 2:8b - - -"),
            50, 80, scale = "penta-la-5",
        ),
        notes(
            "tech-bend-release", 10, "Bend et relâché",
            "Monte la note d'un ton, relâche-la doucement sans regratter, puis enchaîne avec un pull-off.",
            "Pendant le relâché, garde la pression sur la case : la note doit redescendre en continu, sans s'éteindre.",
            tab(2, "3:7b - 3:7r - 3:5p - - - | 2:8b - 2:8r - 2:5p - - -"),
            50, 80, scale = "penta-la-5",
        ),
        notes(
            "tech-vibrato", 10, "Vibrato",
            "Des notes longues qu'on fait « chanter » en poussant et relâchant légèrement la corde, régulièrement.",
            "Un vibrato régulier, ni trop large ni trop rapide : environ cinq petites oscillations par seconde. " +
                "Comme pour le bend, le mouvement vient du poignet.",
            tab(2, "1:5~ - - - - - - - | 2:8~ - - - - - - - | 3:7~ - - - - - - - | 4:7~ - - - - - - -"),
            50, 80, scale = "penta-la-5",
        ),
        notes(
            "tech-tout", 10, "Tout ensemble",
            "Hammer-on, bend, relâché, pull-off et vibrato dans une seule phrase.",
            "Écoute d'abord la phrase plusieurs fois. Chaque technique doit sonner aussi fort qu'une note jouée au médiator.",
            tab(2, "5:5 5:7h 4:5 4:7h 3:5 3:7h - 3:7b | - 3:7r 3:5p - 4:7 4:5p - 4:7~"),
            50, 90, scale = "penta-la-5",
        ),

        // 11. Gammes pour le solo
        notes(
            "gam-penta-mi", 11, "Pentatonique de Mi, cordes à vide",
            "La première gamme du soliste : deux notes par corde, en montant puis en redescendant.",
            "Doigt 2 sur la 2e case, doigt 3 sur la 3e. Joue chaque note bien séparée. " +
                "Toutes les notes de cette gamme sonnent bien sur les grilles en Mi mineur.",
            tab(2, "6:0 6:3 5:0 5:2 4:0 4:2 3:0 3:2 | 2:0 2:3 1:0 1:3 1:0 2:3 2:0 3:2 | 3:0 4:2 4:0 5:2 5:0 6:3 6:0 -"),
            50, 110, scale = "penta-mi-0",
        ),
        notes(
            "gam-penta-la", 11, "Pentatonique de La en 5e case",
            "La position de solo la plus utilisée du rock et du blues.",
            "Index en 5e case pour toutes les notes de la 5e case, annulaire en 7e, auriculaire en 8e. " +
                "La note La (la fondamentale) est sur la 6e corde, la 4e corde et la 1re corde : repère-la.",
            tab(2, "6:5 6:8 5:5 5:7 4:5 4:7 3:5 3:7 | 2:5 2:8 1:5 1:8 1:5 2:8 2:5 3:7 | 3:5 4:7 4:5 5:7 5:5 6:8 6:5 -"),
            50, 110, scale = "penta-la-5",
        ),
        notes(
            "gam-blues-la", 11, "Gamme blues de La",
            "La pentatonique de La, plus la « blue note » (Mi bémol) sur la corde de La et sur la corde de Sol.",
            "La blue note est une note de passage : elle crée une tension qu'on résout tout de suite sur la note voisine.",
            tab(2, "6:5 6:8 5:5 5:6 5:7 4:5 4:7 3:5 | 3:7 3:8 2:5 2:8 1:5 1:8 1:5 2:8 | 2:5 3:8 3:7 3:5 4:7 4:5 5:7 5:6 | 5:5 6:8 6:5 - - - - -"),
            50, 100, scale = "blues-la-5",
        ),
        notes(
            "gam-penta-3", 11, "Pentatonique par groupes de trois",
            "La gamme en triolets, trois notes à la fois : 1-2-3, 2-3-4, 3-4-5… Idéal pour ne plus jouer la gamme « bêtement » de bas en haut.",
            "Compte « 1-2-3, 2-2-3 ». Médiator alterné strict : bas-haut-bas, puis haut-bas-haut.",
            tab(3, "6:5 6:8 5:5 6:8 5:5 5:7 5:5 5:7 4:5 5:7 4:5 4:7 | 4:5 4:7 3:5 4:7 3:5 3:7 3:5 3:7 2:5 3:7 2:5 2:8 | 2:5 2:8 1:5 2:8 1:5 1:8 1:5 - - - - -"),
            45, 90, scale = "penta-la-5",
        ),
        notes(
            "gam-penta-sol-maj", 11, "Pentatonique majeure de Sol",
            "Les mêmes cases que la pentatonique de Mi, mais on part du Sol et on y revient : le son devient joyeux.",
            "Une même position peut servir deux gammes : tout dépend de la note autour de laquelle on tourne.",
            tab(2, "6:3 5:0 5:2 4:0 4:2 3:0 3:2 2:0 | 2:3 1:0 1:3 - 1:0 2:3 2:0 3:2 | 3:0 4:2 4:0 5:2 5:0 6:3 - -"),
            50, 110, scale = "penta-sol-maj-0",
        ),

        // 12. Licks
        notes(
            "lick-blues-1", 12, "Lick blues : le bend de la 3e corde",
            "Un bend, un relâché, un pull-off, et on finit sur la fondamentale, sur un vrai blues shuffle en La.",
            "Le shuffle balance : « Taaa-ga Taaa-ga ». Laisse respirer les silences, ils font partie du lick.",
            tab(3, "3:7b - - - - 3:7r 3:5p - 4:7 - - - | 1:5 - - 2:8 - 2:5 4:7~ - - - - -"),
            60, 90, backing = "blues-la", scale = "blues-la-5",
        ),
        notes(
            "lick-blues-2", 12, "Lick blues : la descente",
            "La pentatonique de La qui dévale, deux notes par corde, en swing.",
            "Joue les notes par paires « longue-courte ». La dernière note, vibrée, doit chanter.",
            tab(3, "1:8 - 1:5 2:8 - 2:5 3:7 - 3:5 4:7 - - | 4:5 - 5:7 5:5 - 6:8 6:5~ - - - - -"),
            60, 90, backing = "blues-la", scale = "blues-la-5",
        ),
        notes(
            "lick-blues-3", 12, "Lick blues : la blue note",
            "Hammer-on à travers la blue note sur la corde de La, puis pull-offs sur la corde de Sol.",
            "Les hammer-ons s'enchaînent avec l'index, le majeur et l'annulaire, sans regratter.",
            tab(3, "5:5 - 5:6h 5:7h - 4:5 4:7 - - - - - | 3:5 - 3:7 3:8 - 3:7p 3:5p - 4:7 - - -"),
            60, 90, backing = "blues-la", scale = "blues-la-5",
        ),
        notes(
            "lick-rock-mi", 12, "Lick rock : pull-offs sur cordes à vide",
            "Des pull-offs vers les cordes à vide, de l'aigu au grave, sur un rock en Mi mineur.",
            "Le doigt qui tire fait sonner la corde à vide : tire-le légèrement vers le sol. Avec un peu de saturation, c'est très rock.",
            tab(2, "1:3 1:0p 2:3 2:0p 3:2 3:0p 4:2 4:0p | 5:2 5:0p 6:3 - 6:0 - - -"),
            70, 120, backing = "rock-mi", scale = "penta-mi-0",
        ),
        notes(
            "lick-pop-sol", 12, "Mélodie pop en Sol",
            "Une petite mélodie de quatre mesures, une par accord, avec un hammer-on et un slide.",
            "Pense « chanter » plutôt que « jouer une gamme » : chaque mesure se termine sur une note de l'accord.",
            tab(2, "3:0 - 3:2 - 2:0 - 2:3 - | 2:3 - 2:0 - 3:2 - - - | 4:2 - 4:5/ - 3:2 - 2:0 - | 2:0 2:3h - 2:0 3:2 - 3:0 -"),
            60, 100, backing = "pop-sol", scale = "penta-sol-maj-0",
        ),
        notes(
            "lick-funk-mi", 12, "Riff funk en Mi",
            "Des notes courtes en doubles croches, bien calées sur le groove.",
            "Étouffe chaque note juste après l'avoir jouée en relâchant la pression de la main gauche : c'est ce qui rend le funk percutant.",
            tab(4, "6:0 - - 6:3 - - 5:0 - 5:2 - - - 5:0 - 6:3 - | 4:2 - - 4:0 - - 5:2 - 5:0 - - - 6:3 - 6:0 -"),
            60, 92, backing = "funk-mi", scale = "penta-mi-0",
        ),

        // 13. Solos simples
        notes(
            "solo-rock-mi", 13, "Premier solo : rock en Mi mineur",
            "Huit mesures sur la pentatonique de Mi à vide, sur un accompagnement rock.",
            "Écoute-le plusieurs fois avant de le jouer. Commence lentement, puis laisse le tempo monter. " +
                "Quand tu le connais, joue-le à ta façon : change une note, ajoute un hammer-on…",
            tab(2, "6:0 - 6:3 - 5:0 - 5:2 - | 4:2 - - - 4:0 - 4:2 - | 3:0 - 3:2 - 3:0 - 4:2 - | 4:0 - - - 5:2 - - - | " +
                "1:0 - 1:3 - 1:0 - 2:3 - | 2:0 - 2:3 - 2:0 - - - | 3:2 - 3:0 - 4:2 - 3:0 - | 4:2~ - - - - - - -"),
            70, 100, backing = "rock-mi", scale = "penta-mi-0",
        ),
        notes(
            "solo-blues-la", 13, "Solo blues en La : 12 mesures",
            "Un vrai chorus de blues sur toute la grille, en reprenant les licks du niveau précédent.",
            "Repère les changements d'accords : le bend sur Ré7 (mesure 5) vise la quinte de l'accord, " +
                "celui sur Mi7 (mesure 9) vise sa fondamentale. Ces notes « collent » à l'accord.",
            tab(3, "3:7b - - - - 3:7r 3:5p - 4:7 - - - | 1:5 - - 2:8 - 2:5 4:7~ - - - - - | " +
                "2:5 - 2:8 - - 2:5 3:7 - - 3:5 - - | 4:7~ - - - - - - - - - - - | " +
                "2:8b - - - - 2:8r 2:5p - 3:7 - - - | 3:5 - - 4:7 - - 4:5 - - - - - | " +
                "1:8 - 1:5 2:8 - 2:5 3:7 - 3:5 4:7 - - | 4:5 - 5:7 5:5 - 6:8 6:5~ - - - - - | " +
                "2:5 - - - - - 3:7b - - - - - | 3:7r - 3:5p - - 4:7 - - - - - - | " +
                "5:5 - 5:6h 5:7h - 4:5 4:7 - - - - - | 3:5 - 3:7 3:8 - 3:7p 3:5p - 4:7 - 5:7 -"),
            60, 90, backing = "blues-la", scale = "blues-la-5",
        ),
        notes(
            "solo-ballade-lam", 13, "Ballade en La mineur : faire chanter les notes",
            "Huit mesures lentes avec des bends et du vibrato, sur une ballade.",
            "Moins de notes, plus d'expression : chaque note longue reçoit un vibrato, et les bends doivent tomber juste.",
            tab(2, "1:5~ - - - - - 1:8 - | 2:8b - - - 2:8r - 2:5p - | 3:5 - - - 3:7 - 2:5 - | 2:8 - 2:5 - 3:7~ - - - | " +
                "4:7 - 3:5 - 3:7 - 2:5 - | 2:8 - 1:5 - 1:8 - 1:5 - | 2:8 - 2:5 - 3:7 - 3:5 - | 3:7b~ - - - - - - -"),
            56, 76, backing = "ballade-lam", scale = "penta-la-5",
        ),
    )

    /** Tous les exercices, échauffement (niveau 0) en tête, puis le parcours dans l'ordre. */
    val all: List<Exercise> = raw.sortedBy { it.level }

    /** Échauffements : hors parcours, toujours accessibles. */
    val warmups: List<Exercise> = all.filter { it.level == WARMUP }

    /** Le parcours, niveau par niveau : chaque exercice validé débloque le suivant. */
    val path: List<Exercise> = all.filter { it.level != WARMUP }

    val levels: List<Int> = path.map { it.level }.distinct()

    fun byId(id: String) = all.firstOrNull { it.id == id }

    fun inLevel(level: Int) = all.filter { it.level == level }

    /** Exercice suivant dans le même ensemble (échauffement ou parcours), ou null à la fin. */
    fun next(ex: Exercise): Exercise? {
        val list = if (ex.level == WARMUP) warmups else path
        return list.getOrNull(list.indexOf(ex) + 1)
    }

    const val WARMUP = 0

    fun levelName(level: Int) = when (level) {
        0 -> "Échauffement"
        1 -> "Premiers accords"
        2 -> "Enchaîner les accords"
        3 -> "Gratter en rythme"
        4 -> "Croches et aller-retour"
        5 -> "La rythmique pop"
        6 -> "Power chords et palm mute"
        7 -> "Styles"
        8 -> "Accords barrés"
        9 -> "Main gauche : détente et placement"
        10 -> "Techniques du solo"
        11 -> "Gammes pour le solo"
        12 -> "Licks sur accompagnement"
        13 -> "Solos simples"
        else -> "Niveau $level"
    }

    /** « Niveau 3 · Gratter en rythme ». */
    fun levelTitle(level: Int) = if (level == WARMUP) levelName(level) else "Niveau $level · ${levelName(level)}"

    fun levelIcon(level: Int) = when (level) {
        0 -> "🔥"
        1 -> "🖐️"
        2 -> "🔁"
        3 -> "⬇️"
        4 -> "↕️"
        5 -> "🎵"
        6 -> "🤘"
        7 -> "🌴"
        8 -> "💪"
        9 -> "🤲"
        10 -> "🎯"
        11 -> "🎼"
        12 -> "🎸"
        13 -> "⭐"
        else -> "🎸"
    }

    fun levelSummary(level: Int) = when (level) {
        0 -> "Chromatique, araignée, médiator alterné : 5 minutes avant chaque séance"
        1 -> "Poser les doigts et faire sonner les 7 accords de base"
        2 -> "Passer d'un accord à l'autre en une minute"
        3 -> "Rondes, blanches et noires avec le métronome"
        4 -> "Le va-et-vient régulier de la main droite"
        5 -> "Le grattage le plus joué au monde"
        6 -> "Le son du rock : notes graves étouffées"
        7 -> "Ballade, reggae, funk et blues"
        8 -> "Le Fa et le Si mineur barrés"
        9 -> "Juste assez de pression, doigts pivots, arpèges"
        10 -> "Hammer-on, pull-off, slide, bend, vibrato"
        11 -> "Pentatoniques et gamme blues"
        12 -> "Des phrases toutes faites, sur un vrai accompagnement"
        13 -> "Trois solos complets à jouer sur l'accompagnement"
        else -> ""
    }
}
