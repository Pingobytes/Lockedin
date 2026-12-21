package com.lockedin.morning.learn

import java.util.Random

/** Quick trivia: true or false, and 3 choices. Facts that do not change. A round is 10 questions. */
object Trivia {
    const val ROUND = 10

    class Q(val text: String, val options: List<String>, val answer: Int)

    private fun tf(text: String, truth: Boolean) = Q(text, listOf("True", "False"), if (truth) 0 else 1)
    /** The first choice is the right one. [round] mixes the order. */
    private fun mc(text: String, right: String, a: String, b: String) = Q(text, listOf(right, a, b), 0)

    val ALL: List<Q> = listOf(
        // Science
        mc("How many planets does the Sun have?", "8", "7", "9"),
        mc("Which planet is closest to the Sun?", "Mercury", "Venus", "Mars"),
        tf("The Sun is a star.", true),
        tf("Sound travels faster than light.", false),
        mc("Which gas do plants take in from the air?", "Carbon dioxide", "Oxygen", "Nitrogen"),
        mc("What is the chemical symbol for gold?", "Au", "Ag", "Go"),
        mc("What is the chemical formula of water?", "H2O", "HO2", "H2O2"),
        mc("How many bones does an adult human have?", "206", "186", "256"),
        tf("Humans have two lungs.", true),
        mc("Which planet is the largest?", "Jupiter", "Saturn", "Neptune"),
        mc("Which planet is called the Red Planet?", "Mars", "Venus", "Jupiter"),
        tf("Light from the Sun takes about 8 minutes to reach Earth.", true),
        tf("The Moon is bigger than the Earth.", false),
        mc("Which force pulls things down to the ground?", "Gravity", "Magnetism", "Friction"),
        tf("Diamond is made of carbon.", true),
        mc("Which is the hardest natural material?", "Diamond", "Quartz", "Iron"),
        tf("A bolt of lightning is hotter than the surface of the Sun.", true),
        mc("At what temperature does water freeze, in degrees Celsius?", "0", "32", "-10"),
        mc("Which organs clean the blood and make urine?", "Kidneys", "Liver", "Lungs"),
        mc("Which blood cells carry oxygen?", "Red blood cells", "White blood cells", "Platelets"),
        tf("Sound cannot travel through empty space.", true),
        mc("Which planet is famous for its bright rings?", "Saturn", "Venus", "Mars"),
        tf("Mars has two moons.", true),
        tf("Venus is hotter than Mercury at the surface.", true),
        mc("Which vitamin does your skin make in the sun?", "Vitamin D", "Vitamin C", "Vitamin B12"),
        mc("Which metal is liquid at room temperature?", "Mercury", "Iron", "Copper"),
        mc("Which gas is most of the air on Earth?", "Nitrogen", "Oxygen", "Carbon dioxide"),
        mc("Which part of a plant takes in water from the soil?", "Roots", "Leaves", "Flowers"),
        mc("In which unit do we measure how loud a sound is?", "Decibel", "Kilogram", "Newton"),
        mc("In which unit do we measure electric current?", "Ampere", "Metre", "Kelvin"),
        tf("Water is made of hydrogen and oxygen.", true),
        tf("The Earth goes around the Sun.", true),
        tf("A year on Earth has about 365 days.", true),
        mc("How many hours does the Earth take to turn once?", "About 24", "About 12", "About 48"),
        mc("What do we call a star's group of planets and moons?", "A solar system", "A galaxy", "A comet"),
        tf("Ice floats on water.", true),
        tf("Humans can breathe in space without help.", false),
        mc("What is the centre of an atom called?", "The nucleus", "The cell", "The orbit"),
        // Geography
        mc("Which is the largest ocean?", "Pacific", "Atlantic", "Indian"),
        mc("Which is the largest continent?", "Asia", "Africa", "Europe"),
        mc("Which continent is the smallest?", "Australia", "Europe", "Antarctica"),
        tf("Mount Everest is the highest mountain above sea level.", true),
        tf("The Sahara desert is in Africa.", true),
        mc("Which country has the shape of a boot?", "Italy", "Spain", "Greece"),
        mc("Which country is the largest by area?", "Russia", "Canada", "China"),
        mc("Which is the largest hot desert?", "Sahara", "Gobi", "Kalahari"),
        tf("Antarctica is the coldest continent.", true),
        tf("The Amazon rainforest is mostly in Brazil.", true),
        tf("Australia is both a country and a continent.", true),
        tf("The equator divides the Earth into a north half and a south half.", true),
        mc("Which ocean is between Africa and Australia?", "Indian", "Atlantic", "Arctic"),
        tf("The river Nile flows through Egypt.", true),
        mc("In which country is the Great Barrier Reef?", "Australia", "Mexico", "Brazil"),
        tf("Mount Fuji is in Japan.", true),
        mc("Which is the largest island in the world?", "Greenland", "Madagascar", "Borneo"),
        mc("Which river runs through London?", "Thames", "Seine", "Danube"),
        mc("Which river runs through Paris?", "Seine", "Rhine", "Thames"),
        tf("Vatican City is the smallest country in the world.", true),
        tf("Niagara Falls lies on the border of Canada and the United States.", true),
        mc("Which ocean is at the North Pole?", "Arctic", "Pacific", "Indian"),
        tf("Egypt is in Africa.", true),
        tf("The Alps are mountains in Europe.", true),
        tf("Brazil is in North America.", false),
        mc("Which country is home to the pyramids of Giza?", "Egypt", "Mexico", "Peru"),
        // History
        mc("Who was the first person to walk on the Moon?", "Neil Armstrong", "Buzz Aldrin", "Yuri Gagarin"),
        mc("In which year did people first land on the Moon?", "1969", "1959", "1975"),
        tf("The ancient Egyptians built the pyramids.", true),
        mc("Who painted the Mona Lisa?", "Leonardo da Vinci", "Michelangelo", "Raphael"),
        mc("In which year did World War II end?", "1945", "1939", "1950"),
        mc("Who was the first President of the United States?", "George Washington", "Abraham Lincoln", "Thomas Jefferson"),
        mc("In which year did the Titanic sink?", "1912", "1905", "1920"),
        mc("Who was the first person in space?", "Yuri Gagarin", "Neil Armstrong", "Alan Shepard"),
        tf("The ancient Romans spoke Latin.", true),
        mc("In which year did the Berlin Wall fall?", "1989", "1979", "1995"),
        mc("In which year did Columbus first sail across the Atlantic to the Americas?", "1492", "1392", "1592"),
        mc("Who wrote Romeo and Juliet?", "William Shakespeare", "Charles Dickens", "Jane Austen"),
        mc("Who invented the printing press in Europe?", "Johannes Gutenberg", "Isaac Newton", "Galileo"),
        mc("In which year did the Wright brothers first fly?", "1903", "1893", "1923"),
        tf("The Olympic Games began in ancient Greece.", true),
        mc("In which year did the French Revolution begin?", "1789", "1689", "1889"),
        tf("The Inca people built Machu Picchu.", true),
        mc("Who discovered penicillin?", "Alexander Fleming", "Louis Pasteur", "Marie Curie"),
        tf("The Vikings came from Scandinavia.", true),
        tf("The Colosseum is in Rome.", true),
        tf("Isaac Newton is famous for his laws of motion and gravity.", true),
        tf("The Great Wall of China is in China.", true),
        // Nature
        mc("Which is the largest animal on Earth?", "Blue whale", "African elephant", "Giraffe"),
        tf("Spiders are insects.", false),
        mc("Which is the fastest land animal?", "Cheetah", "Lion", "Horse"),
        tf("Bats are the only mammals that can truly fly.", true),
        mc("Which is the tallest animal?", "Giraffe", "Elephant", "Ostrich"),
        tf("Dolphins are mammals.", true),
        tf("Insects have six legs.", true),
        mc("How many legs does a spider have?", "8", "6", "10"),
        tf("Penguins can fly.", false),
        tf("A tadpole grows into a frog or a toad.", true),
        mc("Which bird lays the largest egg?", "Ostrich", "Eagle", "Penguin"),
        tf("Koalas are bears.", false),
        mc("Which tree grows acorns?", "Oak", "Pine", "Maple"),
        tf("A shark is a fish.", true),
        tf("An octopus has three hearts.", true),
        tf("A camel's hump is full of water.", false),
        tf("Butterflies start life as caterpillars.", true),
        tf("Bees carry pollen from flower to flower.", true),
        tf("Whales breathe air.", true),
        mc("Which is the largest land animal?", "African elephant", "Rhino", "Hippo"),
        tf("Plants give out oxygen.", true),
        mc("What do bees make?", "Honey", "Silk", "Milk"),
        tf("Frogs are reptiles.", false),
        tf("A baby kangaroo is called a joey.", true),
        mc("What is a baby cat called?", "Kitten", "Cub", "Pup"),
        tf("Snakes have legs.", false),
        mc("Which animal is known as the king of the jungle?", "Lion", "Tiger", "Bear"),
    )

    /** 10 different questions in a random order. Choices are mixed, but true comes before false. */
    fun round(r: Random): List<Q> = ALL.shuffled(r).take(ROUND).map { q ->
        if (q.options.size == 2) q else {
            val right = q.options[q.answer]
            val mixed = q.options.shuffled(r)
            Q(q.text, mixed, mixed.indexOf(right))
        }
    }
}
