package com.lockedin.morning.learn

/** The 118 elements for the Periodic table tool. Masses are standard atomic weights to 3 decimals; they are left out where no stable standard value exists. */
object Elements {
    data class Element(val number: Int, val symbol: String, val name: String, val group: String, val mass: String?) {
        /** The row of the periodic table. */
        val period: Int get() = listOf(2, 10, 18, 36, 54, 86, 118).indexOfFirst { number <= it } + 1
    }

    val GROUPS = listOf("Alkali metal", "Alkaline earth metal", "Transition metal", "Post-transition metal", "Metalloid", "Nonmetal", "Halogen", "Noble gas", "Lanthanide", "Actinide", "Unknown properties")

    private const val NAMES = "Hydrogen,Helium,Lithium,Beryllium,Boron,Carbon,Nitrogen,Oxygen,Fluorine,Neon,Sodium,Magnesium,Aluminium,Silicon,Phosphorus,Sulfur,Chlorine,Argon," +
        "Potassium,Calcium,Scandium,Titanium,Vanadium,Chromium,Manganese,Iron,Cobalt,Nickel,Copper,Zinc,Gallium,Germanium,Arsenic,Selenium,Bromine,Krypton," +
        "Rubidium,Strontium,Yttrium,Zirconium,Niobium,Molybdenum,Technetium,Ruthenium,Rhodium,Palladium,Silver,Cadmium,Indium,Tin,Antimony,Tellurium,Iodine,Xenon," +
        "Caesium,Barium,Lanthanum,Cerium,Praseodymium,Neodymium,Promethium,Samarium,Europium,Gadolinium,Terbium,Dysprosium,Holmium,Erbium,Thulium,Ytterbium,Lutetium," +
        "Hafnium,Tantalum,Tungsten,Rhenium,Osmium,Iridium,Platinum,Gold,Mercury,Thallium,Lead,Bismuth,Polonium,Astatine,Radon," +
        "Francium,Radium,Actinium,Thorium,Protactinium,Uranium,Neptunium,Plutonium,Americium,Curium,Berkelium,Californium,Einsteinium,Fermium,Mendelevium,Nobelium,Lawrencium," +
        "Rutherfordium,Dubnium,Seaborgium,Bohrium,Hassium,Meitnerium,Darmstadtium,Roentgenium,Copernicium,Nihonium,Flerovium,Moscovium,Livermorium,Tennessine,Oganesson"

    private const val SYMBOLS = "H,He,Li,Be,B,C,N,O,F,Ne,Na,Mg,Al,Si,P,S,Cl,Ar,K,Ca,Sc,Ti,V,Cr,Mn,Fe,Co,Ni,Cu,Zn,Ga,Ge,As,Se,Br,Kr," +
        "Rb,Sr,Y,Zr,Nb,Mo,Tc,Ru,Rh,Pd,Ag,Cd,In,Sn,Sb,Te,I,Xe,Cs,Ba,La,Ce,Pr,Nd,Pm,Sm,Eu,Gd,Tb,Dy,Ho,Er,Tm,Yb,Lu," +
        "Hf,Ta,W,Re,Os,Ir,Pt,Au,Hg,Tl,Pb,Bi,Po,At,Rn,Fr,Ra,Ac,Th,Pa,U,Np,Pu,Am,Cm,Bk,Cf,Es,Fm,Md,No,Lr," +
        "Rf,Db,Sg,Bh,Hs,Mt,Ds,Rg,Cn,Nh,Fl,Mc,Lv,Ts,Og"

    /** Atomic number to mass. Only values that are known for sure. */
    private const val MASSES = "1=1.008,2=4.003,3=6.94,4=9.012,5=10.81,6=12.011,7=14.007,8=15.999,9=18.998,10=20.180,11=22.990,12=24.305,13=26.982,14=28.085,15=30.974,16=32.06,17=35.45,18=39.948," +
        "19=39.098,20=40.078,21=44.956,22=47.867,23=50.942,24=51.996,25=54.938,26=55.845,27=58.933,28=58.693,29=63.546,30=65.38,31=69.723,32=72.630,33=74.922,34=78.971,35=79.904,36=83.798," +
        "37=85.468,38=87.62,39=88.906,40=91.224,41=92.906,42=95.95,44=101.07,45=102.906,46=106.42,47=107.868,48=112.414,49=114.818,50=118.710,51=121.760,52=127.60,53=126.904,54=131.293," +
        "55=132.905,56=137.327,57=138.905,58=140.116,59=140.908,60=144.242,62=150.36,63=151.964,64=157.25,65=158.925,66=162.500,67=164.930,68=167.259,69=168.934,70=173.045,71=174.967," +
        "72=178.49,73=180.948,74=183.84,75=186.207,76=190.23,77=192.217,78=195.084,79=196.967,80=200.592,81=204.38,82=207.2,83=208.980,90=232.038,91=231.036,92=238.029"

    private fun groupOf(n: Int): String = when (n) {
        1, 6, 7, 8, 15, 16, 34 -> "Nonmetal"
        3, 11, 19, 37, 55, 87 -> "Alkali metal"
        4, 12, 20, 38, 56, 88 -> "Alkaline earth metal"
        5, 14, 32, 33, 51, 52 -> "Metalloid"
        9, 17, 35, 53, 85 -> "Halogen"
        2, 10, 18, 36, 54, 86 -> "Noble gas"
        13, 31, 49, 50, 81, 82, 83, 84 -> "Post-transition metal"
        in 57..71 -> "Lanthanide"
        in 89..103 -> "Actinide"
        in 109..118 -> "Unknown properties"
        else -> "Transition metal"
    }

    val ALL: List<Element> by lazy {
        val names = NAMES.split(","); val symbols = SYMBOLS.split(",")
        val masses = MASSES.split(",").associate { p -> p.split("=").let { it[0].toInt() to it[1] } }
        names.indices.map { Element(it + 1, symbols[it], names[it], groupOf(it + 1), masses[it + 1]) }
    }

    private val ALIASES = mapOf("aluminum" to 13, "cesium" to 55, "sulphur" to 16)

    /** Elements that match a typed name, symbol or number. A blank search gives all of them. */
    fun search(q: String): List<Element> {
        val t = q.trim().lowercase()
        if (t.isEmpty()) return ALL
        val n = t.toIntOrNull()
        if (n != null) return ALL.filter { it.number == n }
        val alias = ALIASES.filterKeys { it.startsWith(t) }.values.toSet()
        return ALL.filter { it.symbol.lowercase() == t || it.name.lowercase().contains(t) || it.number in alias }
            .sortedBy { if (it.symbol.lowercase() == t) 0 else if (it.name.lowercase().startsWith(t)) 1 else 2 }
    }
}
