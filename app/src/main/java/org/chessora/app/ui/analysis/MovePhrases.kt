package org.chessora.app.ui.analysis

/**
 * Dizionario delle frasi del commento alle mosse (vedi [MoveExplainer]).
 *
 * Ogni elenco è un "cassetto" di varianti equivalenti: per ogni mossa se ne sceglie una tra
 * quelle usate meno finora nella partita, così il commento non si ripete. I segnaposto tra
 * graffe vengono sostituiti con i dati della mossa; una frase che usa un segnaposto non
 * disponibile per quella mossa viene saltata.
 *
 * Segnaposto: {side}/{opp} = "il Bianco"/"il Nero" (chi ha mosso / l'avversario),
 * {delside}/{delopp} = "del Bianco"…, {n} = numero della mossa, {san} = mossa giocata,
 * {best} = mossa migliore, {reply} = risposta migliore dell'avversario, {pz}/{unpz} = pezzo
 * coinvolto con articolo determinativo/indeterminativo, {o} = desinenza del pezzo (o/a),
 * {lo} = pronome del pezzo (lo/la), {targets} = pezzi attaccati da una forchetta,
 * {matein} = "matto in 3 mosse", {da}/{a} = valutazione prima/dopo (nome),
 * {daa}/{aa} = valutazione prima/dopo (aggettivo), {pct} = punti percentuali persi,
 * {d} = frammento che descrive cosa fa una mossa (cassetti D_*).
 */
internal object MovePhrases {

    /* ------------------------------------------------------------ esclamazioni (solo a voce) */
    // Dette prima del commento, con un tono più acceso. Le voci vuote fanno sì che non ci
    // siano sempre: un'esclamazione a ogni mossa stancherebbe.

    val I_BLUNDER = listOf(
        "Ahi ahi ahi!", "Oh no!", "Accidenti!", "Ahia!", "Che disastro!", "Ops!", "Mamma mia!",
        "Attenzione!", "Ecco il patatrac!", "Oh, che peccato!", "Ahi!", "Questa fa male!",
        "Caspita, no!", "Uh, che svista!", "",
    )
    val I_MISTAKE = listOf(
        "Ahi!", "Ops!", "Mmh, no.", "Peccato!", "Attenzione!", "Eh, no.", "Uhm…", "Così no!", "", "", "",
    )
    val I_INACCURACY = listOf(
        "Mmh.", "Uhm…", "Si poteva fare meglio.", "Quasi.", "Non proprio.", "", "", "", "", "",
    )
    val I_MISS = listOf(
        "Che occasione persa!", "Peccato!", "Ahi, sfumata!", "Era lì, a portata di mano!",
        "Oh, che spreco!", "Accidenti, era vinta!", "Che peccato!", "",
    )
    val I_GREAT = listOf(
        "Wow!", "Bellissima!", "Spettacolare!", "Applausi!", "Che mossa!", "Bravo!", "Magnifica!",
        "Da maestro!", "Fantastico!", "Chapeau!",
    )
    val I_BEST = listOf(
        "Perfetto!", "Esatto!", "Ottimo!", "Benissimo!", "Proprio così!", "Bene!", "", "", "", "",
    )
    val I_SUMMARY = listOf(
        "Bene, vediamo com'è andata!", "Ecco il resoconto della partita!", "Allora, tiriamo le somme!",
        "Partita analizzata, ecco il verdetto!", "Vediamo insieme com'è andata!",
    )

    /* ------------------------------------------------------------ apertura del commento */

    val H_BLUNDER = listOf(
        "Mossa {n}: {san} è un errore grave.",
        "Errore grave {delside} alla mossa {n}.",
        "Alla mossa {n} {side} commette un errore grave con {san}.",
        "Attenzione a {san}: è una svista pesante.",
        "{san} è un errore grave, e costa caro.",
        "Qui {side} sbaglia di grosso: {san}.",
        "Brutto momento per {side}: {san} è un errore grave.",
        "Con {san} {side} compromette la partita.",
        "Mossa {n}, ecco la svista: {san}.",
        "{san}? No, qui {side} sbaglia gravemente.",
        "Errore pesante alla mossa {n}: {san}.",
        "Questa è la mossa che fa male: {san}.",
        "Alla mossa {n} arriva il passo falso più pesante: {san}.",
        "{san} cambia il volto della partita, in peggio per {side}.",
    )

    val H_MISTAKE = listOf(
        "Mossa {n}: {san} è un errore.",
        "Alla mossa {n} {side} sbaglia con {san}.",
        "{san} non va: è un errore.",
        "Errore {delside} alla mossa {n}.",
        "Con {san} {side} peggiora sensibilmente la sua posizione.",
        "Qui {san} è un errore che il computer punisce.",
        "Mossa {n}, {san}: non è la scelta giusta.",
        "{san} è un passo falso.",
        "Alla mossa {n} arriva un errore: {san}.",
        "Peccato per {san}, è un errore.",
        "{san} è una mossa sbagliata, anche se non sembra.",
        "Mossa {n}: qui {side} prende la strada sbagliata con {san}.",
    )

    val H_INACCURACY = listOf(
        "Mossa {n}: {san} è un'imprecisione.",
        "{san} non è sbagliata del tutto, ma è imprecisa.",
        "Piccola imprecisione {delside} alla mossa {n}.",
        "Con {san} {side} perde un po' di terreno.",
        "{san} si può giocare, ma c'era di meglio.",
        "Alla mossa {n} {side} è impreciso: {san}.",
        "Mossa {n}, {san}: non la più precisa.",
        "{san} è un'imprecisione, niente di drammatico.",
        "Qui {side} poteva fare meglio di {san}.",
        "Leggera imprecisione: {san}.",
        "{san} non rovina nulla, ma lascia qualcosa sul tavolo.",
        "Mossa {n}: {san} è un po' approssimativa.",
    )

    val H_MISS = listOf(
        "Mossa {n}: con {san} {side} si lascia sfuggire la vittoria.",
        "Occasione mancata alla mossa {n}.",
        "{san} spreca un vantaggio importante.",
        "Alla mossa {n} {side} aveva la partita in mano, ma gioca {san}.",
        "Qui {side} poteva chiudere la partita, invece gioca {san}.",
        "Peccato: con {san} il vantaggio {delside} si riduce molto.",
        "{san} è un'occasione persa.",
        "Mossa {n}: il colpo vincente c'era, ma {side} gioca {san}.",
        "La vittoria era vicina, ma {san} la allontana.",
        "Alla mossa {n} {side} non approfitta del momento favorevole.",
    )

    val H_GREAT = listOf(
        "Mossa {n}: {san} è una grande mossa!",
        "Ottimo colpo {delside}: {san}!",
        "{san}! Era l'unica mossa davvero buona.",
        "Alla mossa {n} {side} trova {san}, l'unica mossa giusta.",
        "Grande mossa: {san}.",
        "Complimenti per {san}, mossa difficile da trovare.",
        "{san} è la mossa che fa la differenza.",
        "Mossa {n}: {side} non sbaglia e trova {san}.",
        "Bellissima {san}: non c'erano alternative valide.",
        "Che mossa, {san}! {side} trova la via giusta.",
    )

    val H_BEST = listOf(
        "Mossa {n}: {san} è la mossa migliore.",
        "{san}: esattamente la scelta del computer.",
        "Alla mossa {n} {side} gioca la mossa migliore, {san}.",
        "Perfetto: {san} è la prima scelta del motore.",
        "{san} è precisa, la migliore della posizione.",
        "Mossa {n}: {san}, niente da dire.",
        "Ottimo, {san} è la mossa più forte.",
        "Con {san} {side} trova la mossa migliore.",
        "{san}: il computer avrebbe giocato lo stesso.",
        "Mossa giusta al momento giusto: {san}.",
        "Mossa {n}: {side} gioca da manuale, {san}.",
        "{san} è proprio quello che serviva.",
    )

    val H_EXCELLENT = listOf(
        "Mossa {n}: {san} è un'ottima mossa.",
        "{san} è ottima, quasi come la migliore.",
        "Bella scelta {delside}: {san}.",
        "Con {san} {side} gioca in modo preciso.",
        "{san}: mossa solida e corretta.",
        "Alla mossa {n} {side} sceglie bene: {san}.",
        "{san} mantiene tutto sotto controllo.",
        "Mossa {n}: {san} va benissimo.",
        "Ottima {san}, la posizione resta in buone mani.",
        "{san} è una mossa di qualità.",
    )

    val H_GOOD = listOf(
        "Mossa {n}: {san} è una buona mossa.",
        "{san} è giocabile e sensata.",
        "Con {san} {side} fa una scelta ragionevole.",
        "{san}: mossa buona, anche se c'era qualcosa di più preciso.",
        "Alla mossa {n} {side} gioca {san}, una mossa corretta.",
        "{san} va bene, senza strafare.",
        "Mossa {n}: {san}, scelta accettabile.",
        "{san} è una mossa buona.",
        "Niente di male in {san}: è una buona mossa.",
        "{san} tiene la posizione, anche se non è la più precisa.",
    )

    /* ------------------------------------------------------------ sintesi del problema */

    val HINT_ALLOWS_MATE = listOf(
        "Il problema: concede il matto.",
        "Così {side} rischia il matto.",
        "Il re {delside} finisce in una rete di matto.",
        "Ora c'è un matto per {opp}.",
        "Apre la strada a un attacco di matto.",
        "Da qui {opp} può dare matto.",
        "Il re resta senza difese contro il matto.",
        "Il re diventa indifendibile.",
    )

    val HINT_MISSED_MATE = listOf(
        "C'era uno scacco matto da dare.",
        "Si poteva chiudere con il matto.",
        "Il matto era a portata di mano.",
        "Sfugge un matto forzato.",
        "Il re avversario era già in trappola.",
        "C'era una combinazione di matto.",
        "La partita si poteva vincere subito.",
    )

    val HINT_HANGS = listOf(
        "Il problema: {pz} resta indifes{o}.",
        "Così si perde {unpz}.",
        "Lascia {unpz} in presa.",
        "{opp} può vincere {unpz}.",
        "Si regala {unpz} all'avversario.",
        "Il risultato è {unpz} in meno.",
        "{pz} non è più protett{o}.",
        "Costa {unpz}.",
    )

    val HINT_MISSED_MATERIAL = listOf(
        "Si poteva vincere materiale.",
        "C'era {unpz} da prendere.",
        "Sfugge l'occasione di vincere {unpz}.",
        "{unpz} avversari{o} era lì, da prendere.",
        "Il materiale gratis era a portata di mano.",
        "Non si approfitta di un pezzo indifeso.",
    )

    val HINT_MISSED_FORK = listOf(
        "C'era una forchetta vincente.",
        "Sfugge un doppio attacco.",
        "Si poteva attaccare due pezzi insieme.",
        "Un attacco doppio era pronto.",
        "La forchetta era lì, non vista.",
    )

    val HINT_ALLOWS_FORK = listOf(
        "Concede una forchetta.",
        "Permette un doppio attacco.",
        "{opp} può attaccare due pezzi insieme.",
        "Arriva un attacco doppio avversario.",
        "Lascia spazio a una forchetta.",
    )

    val HINT_LET_SLIP = listOf(
        "La vittoria si allontana.",
        "Il grande vantaggio si riduce.",
        "Si spreca una posizione vinta.",
        "Il vantaggio accumulato svanisce.",
        "Era il momento di chiudere.",
        "L'avversario torna in partita.",
    )

    val HINT_ALLOWS_CHECK = listOf(
        "Il re diventa vulnerabile.",
        "Il re resta esposto agli attacchi.",
        "Arrivano scacchi fastidiosi.",
        "Il re {delside} finisce sotto pressione.",
    )

    val HINT_QUEEN_EARLY = listOf(
        "La donna esce troppo presto.",
        "Uscire con la donna così presto è rischioso.",
        "La donna in gioco troppo presto diventa un bersaglio.",
        "Troppa fretta con la donna.",
    )

    val HINT_KING_WALK = listOf(
        "Il re si espone troppo.",
        "Muovere il re ora è pericoloso.",
        "Il re abbandona il suo rifugio.",
        "Il re va a fare una passeggiata pericolosa.",
    )

    val HINT_RIM_KNIGHT = listOf(
        "Il cavallo finisce sul bordo.",
        "Cavallo sul bordo, cavallo sprecato.",
        "Il cavallo perde forza sul bordo.",
    )

    val HINT_WEAKENS_KING = listOf(
        "Indebolisce la difesa del re.",
        "Apre buchi davanti al re.",
        "Il riparo del re si indebolisce.",
        "Lo scudo di pedoni del re si incrina.",
    )

    val HINT_GENERIC = listOf(
        "La posizione peggiora.",
        "C'era una mossa più forte.",
        "Si perde terreno.",
        "{opp} ne approfitta.",
        "Il computer vede di meglio.",
        "La valutazione scende.",
        "Si spreca un tempo prezioso.",
        "L'iniziativa passa all'avversario.",
        "Non è la direzione giusta.",
    )

    /* ------------------------------------------------------------ perché è sbagliata */

    val W_ALLOWS_MATE = listOf(
        "Dopo {san}, {opp} può rispondere {reply} e il matto non si può più evitare.",
        "Ora {opp} ha un {matein}, a cominciare da {reply}.",
        "La risposta {reply} avvia un attacco che porta al {matein}.",
        "{san} toglie una difesa fondamentale: con {reply} {opp} costruisce la rete di matto.",
        "Il re resta senza vie di fuga: {reply} e arriva il {matein}.",
        "Il computer vede un {matein} per {opp}, che inizia con {reply}.",
        "Con {reply} {opp} chiude il re in una gabbia da cui non si esce.",
        "La mossa non tiene conto della minaccia sul re: {reply} e il matto è inevitabile.",
        "Lasciare il re così scoperto è fatale: arriva {reply} e poi il matto.",
        "Prima di muovere bisognava guardare le minacce al re: dopo {reply} non c'è più difesa.",
    )

    /** L'avversario dà matto subito, con la mossa {reply}. */
    val W_ALLOWS_MATE_NOW = listOf(
        "Dopo {san} arriva {reply}, ed è subito scacco matto.",
        "{opp} risponde {reply}: matto immediato.",
        "Con {san} si lascia una porta aperta: {reply} chiude la partita.",
        "Il re resta senza difesa e {reply} è matto.",
        "Bastava controllare le minacce: {reply} dà matto in una mossa.",
        "La risposta {reply} è scacco matto, e la partita finisce lì.",
        "{san} non para la minaccia: {reply}, matto.",
    )

    val W_MISSED_MATE = listOf(
        "Con {best} c'era un {matein}.",
        "Il colpo giusto era {best}, che porta al {matein}.",
        "{best} avrebbe chiuso la partita: {matein}.",
        "Il re avversario era in trappola: con {best} arrivava il {matein}.",
        "Il computer trova un {matein} che inizia con {best}.",
        "Non è stato visto {best}, con un {matein} forzato.",
        "Bastava {best} per avviare un {matein}.",
        "Occasione persa: {best} portava dritto al {matein}.",
        "Con {best} il re avversario non avrebbe avuto scampo.",
        "Controllare sempre scacchi e catture: {best} dava il {matein}.",
    )

    val W_HANGS = listOf(
        "Dopo {san}, {opp} risponde {reply} e vince {unpz}.",
        "{pz} rimane senza protezione e {opp} {lo} prende con {reply}.",
        "{pz} resta indifes{o}: con {reply} {opp} {lo} cattura.",
        "Con {reply} {opp} guadagna {unpz}, che era indifes{o}.",
        "Il problema è {reply}, che vince {unpz}.",
        "Prima di muovere bisogna controllare cosa resta scoperto: qui {pz}, che cade dopo {reply}.",
        "{opp} non perdona: con {reply} {pz} è pers{o}.",
        "Dopo {reply} il bilancio è {unpz} in meno.",
        "{san} non difende {pz}, e {reply} lo dimostra subito.",
        "Si lascia {pz} in balia dell'avversario: arriva {reply}.",
        "La risposta {reply} vince {unpz} senza compensi.",
        "Un controllo in più avrebbe evitato di perdere {unpz} dopo {reply}.",
    )

    val W_HANGS_MOVED = listOf(
        "{san} porta {pz} su una casa attaccata: {opp} {lo} prende con {reply}.",
        "{pz} va in una casa dove non è difes{o}, e {reply} {lo} cattura.",
        "La casa d'arrivo non è sicura: con {reply} {opp} vince {pz}.",
        "{pz} si mette in presa da sol{o}: {reply}.",
        "Spostare {pz} lì significa regalarl{o}: arriva {reply}.",
        "Prima di muovere {pz} bisognava chiedersi chi controlla la casa d'arrivo: {reply} lo punisce.",
        "Su quella casa {pz} è attaccat{o} e non abbastanza difes{o}: {reply}.",
        "{opp} risponde {reply} e {pz} appena moss{o} va pers{o}.",
    )

    val W_MISSED_MATERIAL = listOf(
        "Con {best} si vinceva {unpz}.",
        "{best} avrebbe catturato {pz} avversari{o} senza rischi.",
        "C'era {unpz} da prendere con {best}.",
        "Il computer indica {best}, che vince {unpz}.",
        "{pz} avversari{o} era indifes{o}: bastava {best}.",
        "Era il momento di prendere: {best} vince {unpz}.",
        "Non si è approfittato di {best}, che guadagnava {unpz}.",
        "Materiale gratis lasciato sulla scacchiera: {best} prendeva {pz}.",
        "A ogni mossa conviene guardare cosa si può catturare: qui {best} vinceva {unpz}.",
        "{best} era la mossa: {unpz} in più.",
    )

    val W_MISSED_FORK = listOf(
        "Con {best} si attaccavano insieme {targets}.",
        "{best} era una forchetta su {targets}.",
        "Il doppio attacco {best} colpiva {targets}: qualcosa sarebbe caduto.",
        "Bastava {best} per attaccare contemporaneamente {targets}.",
        "{best} avrebbe messo sotto tiro {targets}, e l'avversario non poteva salvare tutto.",
        "La forchetta {best} su {targets} vinceva materiale.",
        "Non è stata vista {best}, che attaccava {targets}.",
        "Con {best} {targets} finivano sotto attacco nello stesso momento.",
    )

    val W_ALLOWS_FORK = listOf(
        "Dopo {san} arriva {reply}, che attacca insieme {targets}.",
        "{opp} risponde {reply}: forchetta su {targets}.",
        "Con {reply} {opp} colpisce contemporaneamente {targets}.",
        "{san} permette il doppio attacco {reply} contro {targets}.",
        "Il problema è {reply}: {targets} sono attaccati nello stesso momento.",
        "La risposta {reply} mette sotto tiro {targets}, e non si può salvare tutto.",
    )

    val W_LET_SLIP = listOf(
        "La posizione era vinta, ma dopo {san} la vittoria non è più così semplice.",
        "Con {best} il vantaggio restava decisivo.",
        "Si poteva concretizzare con {best}, invece ora l'avversario respira.",
        "Quando si è in vantaggio serve precisione: {best} manteneva il controllo.",
        "{san} lascia rientrare l'avversario in partita.",
        "Il vantaggio costruito finora si riduce molto con {san}.",
        "Con {san} si allenta la presa e {opp} torna a sperare.",
        "Nelle posizioni vinte bisogna cercare la strada più semplice: qui era {best}.",
    )

    val W_ALLOWS_CHECK = listOf(
        "Dopo {san} arriva {reply}, e il re {delside} resta esposto.",
        "Lo scacco {reply} mette in difficoltà il re.",
        "{opp} risponde {reply} e prende l'iniziativa contro il re.",
        "Con {reply} {opp} comincia un attacco al re.",
        "Il re non ha abbastanza difensori: {reply} lo mette subito sotto pressione.",
    )

    val W_QUEEN_EARLY = listOf(
        "Uscire con la donna così presto la espone agli attacchi dei pezzi avversari, che si sviluppano guadagnando tempi.",
        "In apertura la donna va tenuta al sicuro: prima si sviluppano cavalli e alfieri.",
        "La donna in mezzo alla scacchiera diventa un bersaglio: l'avversario la scaccia e intanto si sviluppa.",
        "Muovere più volte la donna in apertura fa perdere tempo prezioso per lo sviluppo.",
        "Prima i pezzi leggeri, poi la donna: è una regola d'oro dell'apertura.",
        "La donna è il pezzo più prezioso: farla uscire subito regala tempi all'avversario.",
    )

    val W_KING_WALK = listOf(
        "Muovere il re con tanti pezzi ancora sulla scacchiera lo espone agli attacchi.",
        "Il re al centro è vulnerabile: meglio arroccare o lasciarlo protetto.",
        "Con le donne ancora in gioco il re deve restare al riparo.",
        "Una passeggiata del re in mediogioco è quasi sempre pericolosa.",
        "Spostando il re si perde anche la possibilità di arroccare.",
        "Il re diventa un bersaglio facile per i pezzi avversari.",
    )

    val W_RIM_KNIGHT = listOf(
        "Un cavallo sul bordo controlla meno case: cavallo sul bordo, cavallo sprecato.",
        "Dal bordo il cavallo controlla solo poche case, mentre al centro sarebbe molto più forte.",
        "Il cavallo rende al massimo al centro della scacchiera, non sul bordo.",
        "Sul bordo il cavallo è fuori dal gioco e difficile da riportare al centro.",
        "Meglio centralizzare il cavallo: sul bordo perde metà della sua forza.",
    )

    val W_WEAKENS_KING = listOf(
        "Muovere i pedoni davanti al re arroccato crea case deboli che l'avversario può sfruttare.",
        "I pedoni davanti al re sono il suo scudo: spostarli apre varchi pericolosi.",
        "Così si indebolisce l'arrocco e il re diventa più vulnerabile.",
        "Ogni pedone mosso davanti al re lascia buchi che non si possono più chiudere.",
        "I pedoni non tornano indietro: quelli davanti al re vanno mossi solo se necessario.",
    )

    val W_GENERIC = listOf(
        "Dopo {san} {opp} risponde {reply} e migliora la sua posizione.",
        "La mossa non risolve i problemi della posizione e {opp} ne approfitta con {reply}.",
        "{san} è troppo lenta: con {reply} {opp} prende l'iniziativa.",
        "Con {reply} l'avversario mostra perché {san} non funziona.",
        "{san} lascia all'avversario una risposta forte: {reply}.",
        "La mossa ha un difetto nascosto, che {reply} mette in evidenza.",
        "Non è una mossa attiva: i pezzi {delside} perdono coordinazione.",
        "Il computer non la considera tra le mosse migliori: la posizione peggiora.",
        "{san} non affronta le minacce dell'avversario.",
        "Si perde un tempo prezioso e {opp} ne approfitta.",
        "La mossa sembra naturale, ma lascia un punto debole.",
        "Con {san} i pezzi restano passivi e l'avversario guadagna spazio.",
    )

    /* ------------------------------------------------------------ cosa andava giocato */

    /** Mossa migliore + descrizione [d] di cosa fa. */
    val B_CONNECT = listOf(
        "Meglio era {best}, che {d}.",
        "La mossa migliore era {best}: {d}.",
        "Il computer suggeriva {best}, che {d}.",
        "Era più forte {best}, che {d}.",
        "Al posto di {san} andava giocata {best}, che {d}.",
        "Si doveva preferire {best}, perché {d}.",
        "La scelta giusta era {best}, che {d}.",
        "Con {best}, invece, {side} {d}.",
        "Più precisa era {best}: {d}.",
        "Il motore preferisce {best}, perché {d}.",
        "Andava considerata {best}, che {d}.",
        "La strada migliore passava per {best}, che {d}.",
        "Giocando {best}, {side} {d}.",
        "Con {best} le cose andavano diversamente: {d}.",
    )

    /** Mossa migliore senza descrizione. */
    /** Pulsante "mossa migliore" su una mossa buona ma non la migliore. */
    val BM_INTRO = listOf(
        "Alla mossa {n} {side} ha giocato {san}, ma c'era di meglio.",
        "{san} va bene, però il motore preferiva un'altra mossa.",
        "Con {san} {side} non sbaglia, ma non trova la mossa più forte.",
        "{san} è giocabile, eppure si poteva fare di più.",
        "Mossa {n}: {san} è buona, ma non la migliore.",
        "Qui {side} gioca {san}; il computer aveva in mente altro.",
    )
    val BM_EVAL = listOf(
        "Con {best} {side} avrebbe avuto il {pb}% di probabilità di vittoria, dopo {san} ne ha il {pp}%.",
        "La differenza: {pb}% di probabilità di vittoria con {best}, {pp}% con {san}.",
        "In numeri, {best} valeva il {pb}% di probabilità di vittoria, {san} il {pp}%.",
        "Giocando {best} le probabilità di vittoria {delside} sarebbero state del {pb}% invece del {pp}%.",
    )
    val BM_TINY = listOf(
        "La differenza è minima: in pratica le due mosse si equivalgono.",
        "Scarto piccolissimo: anche {san} va benissimo.",
        "Differenza quasi nulla, è più una questione di gusto.",
    )

    val B_PLAIN = listOf(
        "Meglio era {best}.",
        "La mossa migliore era {best}.",
        "Il computer avrebbe giocato {best}.",
        "Era preferibile {best}.",
        "La scelta del motore era {best}.",
        "Andava giocata {best}.",
        "Più forte era {best}.",
        "Al posto di {san} c'era {best}.",
    )

    /** Mossa buona giocata + descrizione [d]. */
    val P_CONNECT = listOf(
        "{san} {d}.",
        "Con {san} {side} {d}.",
        "Giocando {san}, {side} {d}.",
        "La mossa {d}.",
        "Qui {san} {d}.",
        "{san} è utile perché {d}.",
        "Con questa mossa {side} {d}.",
        "Il senso di {san}: {d}.",
        "Così {side} {d}.",
    )

    /* ------------------------------------------------------------ cosa fa una mossa */

    val D_MATE = listOf(
        "dà scacco matto e chiude la partita",
        "chiude la partita con lo scacco matto",
        "mette il re avversario in una posizione senza scampo: matto",
        "conclude con un bel matto",
        "dà il matto finale",
    )

    val D_FORCE_MATE = listOf(
        "avvia un {matein}",
        "costruisce un {matein}",
        "porta a un {matein} forzato",
        "mette in moto un attacco che finisce con il {matein}",
        "stringe la rete attorno al re: {matein}",
    )

    val D_PROMOTE = listOf(
        "promuove il pedone",
        "porta il pedone a promozione",
        "trasforma il pedone in un pezzo nuovo",
        "corona la corsa del pedone con la promozione",
    )

    val D_FORK = listOf(
        "attacca insieme {targets}",
        "fa una forchetta su {targets}",
        "colpisce con un doppio attacco {targets}",
        "mette sotto tiro contemporaneamente {targets}",
        "minaccia nello stesso momento {targets}",
    )

    val D_WIN_MATERIAL = listOf(
        "vince {unpz}",
        "cattura {pz} avversari{o}",
        "guadagna {unpz} senza concedere nulla",
        "prende {pz} rimast{o} senza difesa",
        "porta a casa {unpz}",
        "vince materiale: {unpz} in più",
        "approfitta di {pz} indifes{o}",
    )

    val D_RECAPTURE = listOf(
        "riprende {pz} e ristabilisce il materiale",
        "ricattura subito, mantenendo l'equilibrio",
        "recupera il materiale appena perso",
        "completa il cambio riprendendo {pz}",
    )

    val D_TRADE = listOf(
        "semplifica con un cambio",
        "cambia {pz} e alleggerisce la posizione",
        "scambia i pezzi al momento giusto",
        "cambia un pezzo attivo dell'avversario",
    )

    val D_TRADE_AHEAD = listOf(
        "semplifica, cosa utile quando si è in vantaggio di materiale",
        "cambia i pezzi: con materiale in più conviene semplificare",
        "avvicina il finale, dove il vantaggio pesa di più",
        "riduce il materiale e toglie speranze all'avversario",
    )

    val D_CASTLE = listOf(
        "mette il re al sicuro e collega le torri",
        "arrocca: re protetto e torre pronta a entrare in gioco",
        "porta il re al riparo, come si deve fare in apertura",
        "completa l'arrocco, mettendo il re in sicurezza",
        "toglie il re dal centro e attiva la torre",
    )

    val D_DEFEND = listOf(
        "mette in salvo {pz}, che era minacciat{o}",
        "sposta {pz} da una casa pericolosa",
        "salva {pz} dall'attacco",
        "toglie {pz} dalla minaccia avversaria",
    )

    val D_CHECK = listOf(
        "dà scacco e costringe l'avversario a rispondere",
        "dà scacco guadagnando un tempo",
        "mette pressione sul re con uno scacco",
        "obbliga il re avversario a muoversi",
    )

    val D_DEVELOP = listOf(
        "sviluppa {pz} verso il centro",
        "porta in gioco {pz}",
        "mette in campo un altro pezzo, {pz}",
        "sviluppa {pz} su una buona casa",
        "prosegue lo sviluppo con {pz}",
        "attiva {pz}, come si deve fare in apertura",
    )

    val D_CENTER = listOf(
        "occupa il centro con un pedone",
        "conquista spazio al centro",
        "controlla le case centrali",
        "apre linee ai pezzi e prende il centro",
        "lotta per il centro, il cuore della scacchiera",
    )

    val D_PASSED = listOf(
        "spinge il pedone passato verso la promozione",
        "avanza con il pedone passato, che nessun pedone può più fermare",
        "fa correre il pedone passato",
        "avvicina il pedone passato alla casa di promozione",
    )

    val D_ACTIVE_KING = listOf(
        "attiva il re, che nel finale è un pezzo forte",
        "porta il re verso il centro, come si fa nei finali",
        "centralizza il re: nel finale deve partecipare alla lotta",
        "usa il re come pezzo attivo",
    )

    val D_OPEN_FILE = listOf(
        "porta la torre su una colonna aperta",
        "piazza la torre sulla colonna aperta, dove è più forte",
        "occupa la colonna aperta con la torre",
        "attiva la torre su una colonna senza pedoni",
    )

    val D_GENERIC_OPENING = listOf(
        "prosegue l'apertura in modo naturale",
        "segue i principi dell'apertura",
        "prepara lo sviluppo dei pezzi",
        "rafforza la posizione in apertura",
        "mantiene una struttura solida",
    )

    val D_GENERIC_MIDDLE = listOf(
        "migliora la posizione dei pezzi",
        "mantiene l'equilibrio e la pressione",
        "rafforza la posizione con calma",
        "coordina meglio i pezzi",
        "prepara i prossimi piani",
        "tiene sotto controllo le case importanti",
        "limita il gioco dell'avversario",
    )

    val D_GENERIC_END = listOf(
        "migliora la posizione nel finale",
        "avvicina i pezzi agli obiettivi del finale",
        "gioca il finale con precisione",
        "toglie controgioco all'avversario",
    )

    /* ------------------------------------------------------------ chiusure */

    val X_ONLY_MOVE = listOf(
        "Le alternative avrebbero peggiorato molto la posizione.",
        "Tutte le altre mosse perdevano terreno: serviva proprio questa.",
        "Era l'unica mossa che manteneva la posizione.",
        "Non era facile vederla: le altre mosse lasciavano spazio all'avversario.",
        "Il computer conferma: le alternative erano nettamente peggiori.",
    )

    val E_DROP = listOf(
        "Si passa da {da} a {a}.",
        "La valutazione scende: da {da} a {a}.",
        "{side} scivola da {da} a {a}.",
        "Prima c'era {da}, ora {a}.",
        "Il computer valutava {da}; dopo la mossa, {a}.",
        "Il bilancio: da {da} a {a}.",
    )

    val E_SMALL = listOf(
        "Il danno è contenuto, ma la precisione conta.",
        "La valutazione cala di poco, ma è un'occasione sprecata.",
        "Non cambia l'esito della partita, ma è bene saperlo.",
        "Il danno non è enorme, ma ogni tempo perso pesa.",
        "Niente di irreparabile, ma si poteva fare meglio.",
    )

    val E_PCT = listOf(
        "Il computer stima che le probabilità di vittoria scendano di circa {pct} punti.",
        "In termini di probabilità di vittoria, si perdono circa {pct} punti percentuali.",
        "La mossa costa circa {pct} punti di probabilità di vittoria.",
    )

    val E_GAIN = listOf(
        "La posizione migliora: da {daa} diventa {aa}.",
        "Ora la posizione è {aa}.",
        "Con questa mossa la situazione diventa {aa}.",
        "Il computer ora vede una posizione {aa}.",
    )

    /* ------------------------------------------------------------ riassunto della partita */

    val S_INTRO = listOf(
        "Analisi completata.",
        "Ecco il resoconto della partita.",
        "Analisi finita, vediamo com'è andata.",
        "La partita è stata analizzata.",
    )

    val S_SIDE = listOf(
        "{side} ha giocato con una precisione del {acc} per cento{errs}.",
        "Precisione {delside}: {acc} per cento{errs}.",
        "Per {side} la precisione è del {acc} per cento{errs}.",
    )

    val S_CLEAN = listOf(
        "{side} non ha commesso errori importanti.",
        "Partita pulita per {side}, senza errori.",
        "Nessun errore serio per {side}.",
    )

    val S_DECISIVE = listOf(
        "Il momento chiave è la mossa {n} {delside}, {san}.",
        "La partita gira alla mossa {n}, con {san} {delside}.",
        "Da rivedere soprattutto la mossa {n}: {san}.",
        "L'errore più pesante arriva alla mossa {n}: {san} {delside}.",
    )

    val S_TIP = listOf(
        "Scorri le mosse per sentire la spiegazione di ciascuna.",
        "Tocca una mossa nell'elenco per capire cosa è successo.",
        "Muoviti tra le mosse e ti spiego ogni scelta.",
    )

    /** Valutazione dal punto di vista di chi muove: nome e aggettivo, dalla migliore alla peggiore. */
    val EVAL_NOUN = listOf(
        "una posizione vinta", "un netto vantaggio", "un leggero vantaggio", "una posizione in equilibrio",
        "un leggero svantaggio", "una posizione difficile", "una posizione persa",
    )
    val EVAL_ADJ = listOf(
        "vinta", "nettamente favorevole", "leggermente favorevole", "in equilibrio",
        "leggermente sfavorevole", "difficile", "persa",
    )
}
