package com.lockedin.morning.learn

import java.util.Random

/** Capital cities. Only countries with one clear, undisputed capital. A round is 10 questions with 4 choices. */
object Capitals {
    const val ROUND = 10

    class Q(val country: String, val options: List<String>, val answer: Int)

    val ALL: List<Pair<String, String>> = """
Afghanistan=Kabul
Albania=Tirana
Algeria=Algiers
Angola=Luanda
Argentina=Buenos Aires
Armenia=Yerevan
Australia=Canberra
Austria=Vienna
Azerbaijan=Baku
Bangladesh=Dhaka
Belarus=Minsk
Belgium=Brussels
Bhutan=Thimphu
Bosnia and Herzegovina=Sarajevo
Botswana=Gaborone
Brazil=Brasília
Brunei=Bandar Seri Begawan
Bulgaria=Sofia
Cambodia=Phnom Penh
Cameroon=Yaoundé
Canada=Ottawa
Chile=Santiago
China=Beijing
Colombia=Bogotá
Costa Rica=San José
Croatia=Zagreb
Cuba=Havana
Cyprus=Nicosia
Czechia=Prague
Denmark=Copenhagen
Dominican Republic=Santo Domingo
Ecuador=Quito
Egypt=Cairo
El Salvador=San Salvador
Estonia=Tallinn
Ethiopia=Addis Ababa
Fiji=Suva
Finland=Helsinki
France=Paris
Georgia=Tbilisi
Germany=Berlin
Ghana=Accra
Greece=Athens
Haiti=Port-au-Prince
Honduras=Tegucigalpa
Hungary=Budapest
Iceland=Reykjavík
India=New Delhi
Indonesia=Jakarta
Iran=Tehran
Iraq=Baghdad
Ireland=Dublin
Italy=Rome
Jamaica=Kingston
Japan=Tokyo
Jordan=Amman
Kazakhstan=Astana
Kenya=Nairobi
Kyrgyzstan=Bishkek
Laos=Vientiane
Latvia=Riga
Lebanon=Beirut
Libya=Tripoli
Lithuania=Vilnius
Madagascar=Antananarivo
Malaysia=Kuala Lumpur
Mali=Bamako
Malta=Valletta
Mexico=Mexico City
Moldova=Chișinău
Mongolia=Ulaanbaatar
Montenegro=Podgorica
Morocco=Rabat
Mozambique=Maputo
Myanmar=Naypyidaw
Namibia=Windhoek
Nepal=Kathmandu
Netherlands=Amsterdam
New Zealand=Wellington
Nicaragua=Managua
Nigeria=Abuja
North Macedonia=Skopje
Norway=Oslo
Oman=Muscat
Pakistan=Islamabad
Panama=Panama City
Papua New Guinea=Port Moresby
Paraguay=Asunción
Peru=Lima
Philippines=Manila
Poland=Warsaw
Portugal=Lisbon
Qatar=Doha
Romania=Bucharest
Russia=Moscow
Rwanda=Kigali
Saudi Arabia=Riyadh
Senegal=Dakar
Serbia=Belgrade
Slovakia=Bratislava
Slovenia=Ljubljana
Somalia=Mogadishu
South Korea=Seoul
Spain=Madrid
Sudan=Khartoum
Sweden=Stockholm
Switzerland=Bern
Syria=Damascus
Tajikistan=Dushanbe
Thailand=Bangkok
Tunisia=Tunis
Turkey=Ankara
Turkmenistan=Ashgabat
Uganda=Kampala
Ukraine=Kyiv
United Arab Emirates=Abu Dhabi
United Kingdom=London
United States=Washington, D.C.
Uruguay=Montevideo
Uzbekistan=Tashkent
Venezuela=Caracas
Vietnam=Hanoi
Zambia=Lusaka
Zimbabwe=Harare
""".trim().lines().map { it.substringBefore('=') to it.substringAfter('=') }

    /** 10 different countries, each with the right capital and 3 other capitals, in a random order. */
    fun round(r: Random): List<Q> = ALL.shuffled(r).take(ROUND).map { (country, capital) ->
        val others = ALL.map { it.second }.filter { it != capital }.shuffled(r).take(3)
        val options = (others + capital).shuffled(r)
        Q(country, options, options.indexOf(capital))
    }
}
