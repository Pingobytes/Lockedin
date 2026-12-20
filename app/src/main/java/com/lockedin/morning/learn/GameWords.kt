package com.lockedin.morning.learn

/** Common English words for Word scramble. Lower case, a to z only, no word twice. */
object GameWords {
    val ALL: List<String> by lazy {
        """
able acid aged also area army away baby back ball band bank base bath bear beat bell belt bend best bike bird bite blow
blue boat body bone book boot born boss both bowl bulk burn bush busy cake calm camp card care case cash cast cell chat
chip city club coal coat code cold cook cool cope copy core corn cost crew crop dark data date dawn dead deal dear deep
deny desk dish disk door dose down draw drew drop drum dual duke dust duty each earn ease east easy edge else even ever
evil exit face fact fail fair fall farm fast fate fear feed feel feet fell felt file fill film find fine fire firm fish
five flat flow food foot ford form fort four free from fuel full fund gain game gate gave gear gift girl give glad goal
goat gold golf gone good gray grew grey grow gulf hair half hall hand hang hard harm hate have head hear heat held hell
help here hero hide high hill hire hold hole holy home hope horn host hour huge hung hunt hurt idea inch into iron item
jack jane jazz join jump jury just keen keep kept kick kill kind king knee knew know lack lady laid lake lamp land lane
last late lead leaf lean leap left lend less life lift like limb lime line link lion list live load loan lock long look
lord lose loss lost loud love luck made mail main make male many mark mask mass meal mean meat meet melt menu mess mild
mile milk mill mind mine miss mode mood moon more most move much music must nail name navy near neck need nest news next
nice nine none noon nose note once only onto open oral oven over pace pack page paid pain pair pale palm park part pass
past path peak pear pick pile pink pipe plan play plot plug plus poem poet pole pond pool poor pork port pose post pour
pray pull pump pure push race rail rain rank rare rate read real rear rely rent rest rice rich ride ring rise risk road
rock role roll roof room root rope rose rude ruin rule rush safe said sail salt same sand save seat seed seek seem seen
self sell send sent ship shoe shop shot show shut sick side sign silk sing sink site size skin slip slow snow soap soft
soil sold sole some song soon sort soul soup spot star stay stem step stir stop such suit sure swim tail take tale talk
tall tank tape task team tear tell tend tent term test text than that them then they thin this tide tidy tile till time
tiny tire toad told toll tone tool tour town trap tray tree trim trip true tube tune turn twin type unit upon urge used
user vale vary vase vast very vest view vine vote wage wait wake walk wall want ward warm warn wash wave weak wear weed
week well went were west what when whip wide wife wild will wind wine wing wipe wire wise wish with wolf wood wool word
wore work worm yard yarn year yoga your zero zone apple bread chair cloud dance dream earth field flame glass grape
green heart horse house juice knife lemon light money mouse mouth night ocean paint paper peach piano plant plate river
sheep shirt smile snake sugar table tiger toast train water wheat whale zebra beach brain brush candle castle cheese
cherry circle coffee cookie desert dinner doctor dragon engine farmer flower forest friend garden guitar hammer island
jacket jungle kitten ladder market monkey mother orange pencil pepper planet pocket potato puzzle rabbit rocket school
silver spider spring square summer sunset ticket tomato tunnel turtle violin window winter yellow
""".trim().split(Regex("\\s+"))
    }
}
