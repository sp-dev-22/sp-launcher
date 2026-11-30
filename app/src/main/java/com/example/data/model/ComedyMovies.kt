package com.example.data.model

/**
 * One comedy film offered as a reward (v1.19.4).
 *
 * [why] is a single short line, written to be read in two seconds on the reward
 * screen — never a review. [industry] is "Bollywood" or "Hollywood", so the card
 * can label the pick without a second list.
 */
data class ComedyMovie(
    val title: String,
    val year: Int,
    val why: String,
    val industry: String
)

/**
 * The reward list: a local, offline list of classic comedies.
 *
 * Nothing here is downloaded and nothing is random on the network — the app
 * only ever picks an index from [ALL]. Bollywood and Hollywood are mixed on
 * purpose, so a week of rewards never looks the same twice. The list is long
 * enough (60 films) that the "one film a week" rule rarely runs out of choices.
 */
object ComedyMovies {

    val ALL: List<ComedyMovie> = listOf(
        // ---- Bollywood ----
        ComedyMovie(
            "Hera Pheri", 2000,
            "Ek galat number, teen broke log, aur poora ghar hil gaya.",
            "Bollywood"
        ),
        ComedyMovie(
            "Phir Hera Pheri", 2006,
            "Paison ka lalach, aur teen dost ek ke baad ek musibat me.",
            "Bollywood"
        ),
        ComedyMovie(
            "Andaz Apna Apna", 1994,
            "Do nalayak ladke, ek rich ladki, aur har dialogue ek meme.",
            "Bollywood"
        ),
        ComedyMovie(
            "Chupke Chupke", 1975,
            "Ek professor apni hi biwi ko dhoka deta hai — sirf comedy ke liye.",
            "Bollywood"
        ),
        ComedyMovie(
            "Gol Maal", 1979,
            "Ek aadmi ko do naam chahiye, aur poora office confuse ho jata hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Jaane Bhi Do Yaaro", 1983,
            "Do photographers ek murder ka photo le lete hain — aur phir sab gadbad.",
            "Bollywood"
        ),
        ComedyMovie(
            "Padosan", 1968,
            "Ek ladka gaana seekhta hai apni padosan ko patane ke liye.",
            "Bollywood"
        ),
        ComedyMovie(
            "Angoor", 1982,
            "Do jodi twins, aur confusion ka aisa jaal ki hasi rukti nahi.",
            "Bollywood"
        ),
        ComedyMovie(
            "Khosla Ka Ghosla", 2006,
            "Ek plot kabza ho jata hai, aur poora parivaar ek plan bana leta hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Munna Bhai M.B.B.S.", 2003,
            "Ek gunda doctor banna chahta hai, aur 'jaadu ki jhappi' duniya badal deti hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Lage Raho Munna Bhai", 2006,
            "Munna ko Gandhi dikhte hain, aur sadak-chhaap gyaan bikne lagta hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "3 Idiots", 2009,
            "Engineering ka dard, aur uspe teen doston ki hasi.",
            "Bollywood"
        ),
        ComedyMovie(
            "Dhamaal", 2007,
            "Chaar nalayak, ek khazana, aur raaste me sab kuch toot-ta hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Welcome", 2007,
            "Ek bhai apni behen ki shaadi karwana chahta hai — bas galat ladke se.",
            "Bollywood"
        ),
        ComedyMovie(
            "Bhagam Bhag", 2006,
            "Ek theatre group, ek missing dancer, aur poori film ka pagalpan.",
            "Bollywood"
        ),
        ComedyMovie(
            "Malamaal Weekly", 2006,
            "Ek gaon ko lottery lagti hai, aur sab ek doosre ko chupate hain.",
            "Bollywood"
        ),
        ComedyMovie(
            "Oye Lucky! Lucky Oye!", 2008,
            "Ek chor bada banne nikalta hai, aur sab usse pyaar karte hain.",
            "Bollywood"
        ),
        ComedyMovie(
            "Bheja Fry", 2007,
            "Ek boring guest ko dinner pe bulaya — ab bachna mushkil hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Delhi Belly", 2011,
            "Teen roommates, ek galti se bandha package, aur poori Dilli peeche.",
            "Bollywood"
        ),
        ComedyMovie(
            "Hungama", 2003,
            "Do families, ek misunderstanding, aur ghar bhar me afra-tafri.",
            "Bollywood"
        ),
        ComedyMovie(
            "Deewana Mastana", 1997,
            "Do aashiq ek hi ladki ke peeche — aur dono ek doosre ko nahi jaante.",
            "Bollywood"
        ),
        ComedyMovie(
            "Chachi 420", 1997,
            "Ek pita apni beti ke paas rehne ke liye chachi ban jata hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Vicky Donor", 2012,
            "Ek ladka apni ek 'skill' se paisa kamata hai — aur ghar wale hairan.",
            "Bollywood"
        ),
        ComedyMovie(
            "Fukrey", 2013,
            "Chaar dost, ek shortcut, aur har plan ulta padta hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Stree", 2018,
            "Ek chhota shehar, ek bhoot ki afwaah, aur mardon ki comedy.",
            "Bollywood"
        ),
        ComedyMovie(
            "Badhaai Ho", 2018,
            "Ek badi khabar ghar me aati hai — aur beta sabse zyada sharminda.",
            "Bollywood"
        ),
        ComedyMovie(
            "Bareilly Ki Barfi", 2017,
            "Ek ladki, ek mithai wala, aur ek writer jo apni hi kahani me phans jata hai.",
            "Bollywood"
        ),
        ComedyMovie(
            "Half Ticket", 1962,
            "Kishore Kumar ek bachche ka ticket le kar train chadhta hai.",
            "Bollywood"
        ),

        // ---- Hollywood ----
        ComedyMovie(
            "Some Like It Hot", 1959,
            "Do musicians ladkiyon ki tarah bhes badal ke bhaagte hain.",
            "Hollywood"
        ),
        ComedyMovie(
            "The Great Dictator", 1940,
            "Chaplin ek dictator banta hai — hasi ke saath sabse tez taana.",
            "Hollywood"
        ),
        ComedyMovie(
            "Modern Times", 1936,
            "Machine ke saath chalte-chalte aadmi khud machine ban jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Duck Soup", 1933,
            "Ek poora desh Marx Brothers ke haathon me aa jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Bringing Up Baby", 1938,
            "Ek scientist, ek ladki, aur ek pet cheetah — sab ek hi ghar me.",
            "Hollywood"
        ),
        ComedyMovie(
            "His Girl Friday", 1940,
            "Do pati-patni ek doosre se tez bolte hain, bina saans liye.",
            "Hollywood"
        ),
        ComedyMovie(
            "The Apartment", 1960,
            "Ek clerk apna ghar boss ko udhaar deta hai — aur wahi uski zindagi badal deta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Dr. Strangelove", 1964,
            "Duniya khatam hone wali hai, aur sabse zyada hasi wahi hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Monty Python and the Holy Grail", 1975,
            "King Arthur ki talash me ghode ki jagah nariyal khada hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Monty Python's Life of Brian", 1979,
            "Ek aam aadmi galti se messiah ban jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Airplane!", 1980,
            "Poori film ek ke baad ek joke hai — aur har joke kaam karta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "The Naked Gun", 1988,
            "Ek police officer jo har cheez galat karta hai, phir bhi case solve karta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "This Is Spinal Tap", 1984,
            "Ek rock band apne hi album ka volume 11 pe rakhta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Trading Places", 1983,
            "Ek ameer aur ek gareeb apni jagah badal lete hain.",
            "Hollywood"
        ),
        ComedyMovie(
            "Ferris Bueller's Day Off", 1986,
            "School bunk karne ka sabse accha plan, aur poora shehar gawah.",
            "Hollywood"
        ),
        ComedyMovie(
            "Coming to America", 1988,
            "Ek African prince ladki dhoondhne America chala jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Home Alone", 1990,
            "Ek bachcha ghar me akela, aur choron ke liye poora trap bana deta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Groundhog Day", 1993,
            "Ek hi din baar-baar — aur har baar thoda zyada funny.",
            "Hollywood"
        ),
        ComedyMovie(
            "Mrs. Doubtfire", 1993,
            "Ek pita apne bachchon ke paas rehne ke liye aaya ban jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Dumb and Dumber", 1994,
            "Do dost, ek suitcase, aur poora desh galat jagah.",
            "Hollywood"
        ),
        ComedyMovie(
            "Rush Hour", 1998,
            "Ek Hong Kong cop aur ek loud American — aur zabardast jodi.",
            "Hollywood"
        ),
        ComedyMovie(
            "The Big Lebowski", 1998,
            "Ek aalsi aadmi ka carpet chori hota hai, aur poori film chal padti hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Office Space", 1999,
            "Office ki boring zindagi ko itna sahi pakda hai ki hasi ke saath dard hota hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Legally Blonde", 2001,
            "Ek pink-loving ladki sabko galat sabit kar deti hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "School of Rock", 2003,
            "Ek nakli teacher poore class ko rock band bana deta hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Mean Girls", 2004,
            "School ki politics, aur har line quotable.",
            "Hollywood"
        ),
        ComedyMovie(
            "Anchorman", 2004,
            "Ek news anchor apni hi awaaz sun kar pagal ho jata hai.",
            "Hollywood"
        ),
        ComedyMovie(
            "Superbad", 2007,
            "Do dost ek party ke liye poora shehar khangal dete hain.",
            "Hollywood"
        ),
        ComedyMovie(
            "The Hangover", 2009,
            "Shaadi se pehle ki raat ka koi yaad nahi — aur dulha gayab.",
            "Hollywood"
        ),
        ComedyMovie(
            "Bridesmaids", 2011,
            "Ek shaadi ki taiyari aur sabse zyada gadbad usi me.",
            "Hollywood"
        ),
        ComedyMovie(
            "21 Jump Street", 2012,
            "Do police wale school me undercover bachche ban jaate hain.",
            "Hollywood"
        ),
        ComedyMovie(
            "City Lights", 1931,
            "Chaplin ka tramp, ek andhi ladki, aur bina ek shabd ke hasi.",
            "Hollywood"
        )
    )

    /** The film at [index], clamped so a stale saved index can never crash the screen. */
    fun of(index: Int): ComedyMovie = ALL[index.coerceIn(0, ALL.size - 1)]
}
