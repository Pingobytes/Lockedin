package com.lockedin.morning.learn

private fun lines(text: String) = text.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }

/** Kindness cards: one small kind act on each. */
object Kind {
    val ACTS = lines("""
        Tell someone one thing that they do well.
        Hold a door for the next person.
        Send a friend a message just to say hello.
        Thank a person who cleans a place that you use.
        Let someone go ahead of you in a line.
        Make a drink for someone at home.
        Put away something that you did not leave out.
        Listen to someone without looking at your phone.
        Write a short thank-you note.
        Smile and say good morning first.
        Share a snack.
        Pick up three pieces of litter.
        Ask someone how their day is going, then wait for the answer.
        Give an honest compliment about something a person chose.
        Offer to carry a bag.
        Call a relative you have not talked to for a while.
        Leave a kind note where someone will find it.
        Invite a person who is on their own to join you.
        Say sorry for something small that you have put off.
        Fill the water jug or kettle for the next person.
        Tell a helper at a shop that they did a good job.
        Water a plant that looks thirsty.
        Return something that you borrowed.
        Teach someone a small trick that you know.
        Do one chore for another person without telling them.
        Give away a book that you liked.
        Remember a name and use it.
        Ask a grown-up or older person about their school days.
        Put your shopping trolley back and take one more with it.
        Make room for someone to sit down.
        Say thank you to whoever cooked.
        Cheer on a person who is trying something new.
        Send someone a photo of a happy time you shared.
        Tidy a shared table or desk.
        Let someone else pick the music or the show.
        Wave to a neighbour.
        Share a tip that saved you time.
        Give clothes that do not fit you to a charity.
        Draw a small picture for someone.
        Put food out for the birds, if it is allowed where you are.
        Say something kind about a person who is not there.
        Offer to take a photo for a family or group.
        Check on someone who has been quiet.
        Wipe down something that many people touch.
        Tell a teacher or coach what you learned from them.
        Help someone find the thing they lost.
        Leave the last treat for another person.
        Be patient with someone who is slow today.
        Ask someone to show you their hobby.
        Give a tin or packet of food to a food bank.
        Refill something that is running out, such as soap.
        Forgive a small mistake without a joke about it.
        Walk at the pace of the slowest person.
        Tell a friend a good memory that you have of them.
        Offer your charger.
        Write a good review for a small business you like.
        Greet someone who is new.
        Save a parcel or bring in the bins for a neighbour.
        Say yes to a small game that a child asks for.
        Speak kindly to yourself about one thing you got wrong.
        Give your full attention at one meal.
        Share the credit for something that went well.
        Ask "Do you want help, or just company?"
        Cut or fold something nice out of paper and give it away.
    """)
}

/** One question to think about, for each day. */
object Questions {
    val ALL = lines("""
        What made you smile today?
        What is one thing you are looking forward to?
        Who helped you this week, and how?
        What is something you did well lately?
        What did you learn today?
        What would make tomorrow a little better?
        What is a sound that you like, and why?
        When did you last feel really calm?
        What is something hard that got easier with practice?
        Which small thing at home are you glad to have?
        Who would you like to thank?
        What is a food that reminds you of a good time?
        What did you do today only because you wanted to?
        What is something you changed your mind about?
        What are you curious about right now?
        Which place do you feel most at home in?
        What is a worry that you can put down for tonight?
        What would you do with a free afternoon?
        What is one kind thing someone said to you?
        What gives you energy?
        What drains your energy, and can you do less of it?
        What is a habit that you are proud of?
        What is a habit that you want to start?
        When did you last laugh until it hurt?
        What did you notice outside today?
        What would you tell yourself from one year ago?
        What do you hope to tell yourself one year from now?
        Who do you miss?
        What is a skill you would love to have?
        What is something you made that you liked?
        What was the best part of your week?
        What was the trickiest part of your week, and what helped?
        Which song fits your mood today?
        What is something you can say no to?
        What is something you want to say yes to?
        When do you concentrate best?
        What is a mistake that taught you something useful?
        What does a good morning look like for you?
        What does a good evening look like for you?
        What is one thing you own that you would never give away?
        Who makes you feel like yourself?
        What is a question you wish people asked you?
        What did you finish that you almost gave up on?
        What is something simple that you enjoy?
        Which season suits you best, and why?
        What is a memory from when you were small?
        What is something you do differently from most people?
        If today had a title, what would it be?
        What are you waiting for that you could start now?
        What is one thing you could tidy to feel lighter?
        Who could you help tomorrow?
        What is something you are still figuring out?
        What did your body do well today?
        How did you rest this week?
        What is a smell that takes you somewhere?
        What made you feel brave recently?
        What is something you would like to try just once?
        What did you hear today that you want to remember?
        Which person do you admire, and for what?
        What is a rule that you have for yourself?
        Is there a rule you could drop?
        What do friends come to you for?
        What do you go to friends for?
        What is something that is better than you expected?
        When did you last feel proud of someone else?
        What is a tiny win from today?
        What would you like more of in your days?
        What would you like less of?
        What is a book, film or game that stayed with you?
        What is something in nature that amazes you?
        What is a tradition you like?
        What new tradition would you invent?
        What is one thing you can do today for your future self?
        What did you do when nobody was watching that was good?
        What is a compliment you find hard to believe, and might be true?
        Where would you go if the trip were free?
        What is the nearest nice place you have not visited?
        What is something you know a lot about?
        What would you like to ask an older relative?
        What helps you when you feel stuck?
        What helps you when you feel sad?
        What is something you forgave?
        What did you share today?
        Which part of your day went quickly, and why?
        Which part of your day went slowly?
        What is something you want to remember about this month?
        What is your favourite way to move your body?
        What is something you have that you once wished for?
        What would a perfect ordinary day include?
        What is one fear that has become smaller?
        What is a good decision you made this year?
        Who was easy to be with lately?
        What did you do for fun this week?
        What is something you could explain to a friend?
        What is something you could ask for help with?
        What made you pause today?
        What is one thing you like about your town or street?
        What is something you keep putting off, and what is the first small step?
        What did you appreciate about the weather?
        If you could keep one moment from today, which one?
        What is a word that describes you this week?
        What is something that always cheers you up?
        When did you last try something and enjoy being a beginner?
        What is a sign that you need a break?
        What promise to yourself did you keep?
        What is something generous that you received?
        What would you like to be known for by people close to you?
        What is one thing you understand better than before?
        What small comfort did you enjoy today?
        What are you glad that you did not do?
        What is a place you loved that you want to see again?
        What is something you want to celebrate, even if it is small?
        What did someone else do that made your day easier?
        What matters to you that you did not give time to today?
        How could you give it ten minutes tomorrow?
        What is something funny that happened recently?
        What is a challenge you would enjoy?
        What do you like about the age you are now?
        What is something you hope for someone else?
        What was the first thing you thought about this morning?
        What would you like to think about last tonight?
        What three words fit today?
        What is enough for today?
    """)
}

/** Questions to start a talk, by group. */
object Talk {
    val GROUPS: List<Pair<String, List<String>>> = listOf(
        "Friends" to lines("""
            What is the best thing that happened to you this month?
            What show or game should I try, and why?
            What would we do on a perfect free day?
            What is a small thing that always makes you happy?
            What did you think of me when we first met?
            Which food could you eat every week?
            What is a hobby you would pick up if it were easy?
            What is the funniest thing you remember from school?
            Where would you like us to go one day?
            What song do you never skip?
            What is something you are proud of that few people know?
            What is your best tip for a bad day?
            Which animal matches your mood today?
            What did you want to be when you were little?
            What is a gift you still remember?
            What is something you have changed your mind about?
            Are you a morning person or a night person?
            What is the best advice you have ever had?
            What would you name a boat?
            What is a film you can watch again and again?
            What do you like to do when it rains?
            Which skill of mine would you borrow?
        """),
        "Family" to lines("""
            What is your earliest memory?
            What was your favourite meal as a child?
            What games did you play when you were small?
            What is a family story that you like to hear?
            What did your first home look like?
            Which holiday or trip do you remember best?
            What made you laugh this week?
            What is something you learned from your parents or carers?
            What job would you try for one day?
            What should we cook together next?
            What is the naughtiest thing you did as a child?
            Who was your best friend at school?
            What music was playing when you were young?
            What do you like most about our home?
            If our family had a flag, what would be on it?
            What new tradition should we start?
            What was hard for you when you were my age?
            Which pet would you choose for us?
            What is something you want to teach me?
            What is something you want me to teach you?
            What was the best present you ever gave?
            What would a perfect family evening look like?
        """),
        "Work" to lines("""
            What was your very first job?
            What part of your work do you enjoy most?
            What is a tool or trick that saves you time?
            What did you learn in your first week here?
            What does a good work day look like for you?
            Which job did you imagine doing as a child?
            What helps you focus?
            What is something people do not know about your role?
            What would you like to learn this year?
            Who taught you the most at work?
            What is your favourite lunch near here?
            Tea, coffee or something else?
            What is a problem you liked solving?
            What makes a meeting useful to you?
            How do you like to get feedback?
            What would you change about a normal Monday?
            What is on your desk that is not for work?
            How do you switch off after work?
            What is a project you are proud of?
            If you could swap jobs for a week, with whom?
            What is the best team you were part of, and why?
            What should new people be told on day one?
        """),
        "Deep" to lines("""
            When do you feel most like yourself?
            What do you believe now that you did not five years ago?
            What does being a good friend mean to you?
            What is something that you are grateful for and rarely mention?
            What has been your bravest moment?
            What does a good life look like to you?
            Which person changed how you see things?
            What is a fear that you have grown past?
            What do you wish you had more time for?
            When did a stranger's kindness matter to you?
            What would you like people to remember about you?
            What does home mean to you?
            What is the hardest thing to forgive in yourself?
            What gives you hope?
            What is a lesson that you had to learn twice?
            When do you feel truly rested?
            What question do you still think about?
            What do you find beautiful that others walk past?
            What does courage look like on a normal day?
            What would you do if you knew you could not fail?
            What is something you want to make better in the world?
            How do you like to be comforted?
        """),
        "Silly" to lines("""
            Would you rather have tiny elephants or giant ducks?
            What would a cat say in a job interview?
            If socks could talk, what would they complain about?
            What is the best shape of pasta, and why is it that one?
            You get one useless superpower. Which one?
            What would you put on a sandwich to surprise a king?
            Which vegetable would win a race?
            If you had a theme song for entering rooms, what is it?
            What would the moon taste like?
            Would you rather only hop or only walk backwards?
            What is the worst name for a perfume?
            If pigeons ran the town, what changes first?
            What would you teach a goldfish?
            Which chair in this room has the most to say?
            If your hand became a kitchen tool, which tool?
            What would dragons collect if gold were boring?
            Is a hot dog a sandwich? Defend your answer.
            What would you name a very small cloud?
            If you could be any door, which door?
            What would a robot find confusing about breakfast?
            Which animal would be the worst librarian?
            What hat does a Tuesday wear?
        """),
    )
}
