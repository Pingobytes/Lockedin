package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.pow

class WorkMoneyTest {
    private val D = 0.0001

    @Test fun payConvertsBothWays() {
        val r = PayRate.convert(20.0, PayRate.Per.Hour, 40.0, 52.0)!!
        assertEquals(800.0, r.week, D); assertEquals(41_600.0, r.year, D); assertEquals(41_600.0 / 12, r.month, D)
        val back = PayRate.convert(r.year, PayRate.Per.Year, 40.0, 52.0)!!
        assertEquals(20.0, back.hour, D)
        assertEquals(20.0, PayRate.convert(800.0, PayRate.Per.Week, 40.0, 52.0)!!.hour, D)
        assertEquals(24.0, PayRate.convert(4000.0, PayRate.Per.Month, 40.0, 50.0)!!.hour, D)
        assertEquals(30.0, PayRate.convert(30.0, PayRate.Per.Hour, 20.0, 48.0)!!.hour, D)
        assertEquals(600.0, PayRate.convert(30.0, PayRate.Per.Hour, 20.0, 48.0)!!.week, D)
    }

    @Test fun payRejectsBadHours() {
        assertNull(PayRate.convert(10.0, PayRate.Per.Hour, 0.0, 52.0))
        assertNull(PayRate.convert(10.0, PayRate.Per.Hour, 40.0, 0.0))
        assertNull(PayRate.convert(10.0, PayRate.Per.Hour, 200.0, 52.0))
        assertNull(PayRate.convert(-1.0, PayRate.Per.Hour, 40.0, 52.0))
    }

    @Test fun overtime() {
        val p = OvertimePay.pay(20.0, 40.0, 5.0, 1.5)!!
        assertEquals(800.0, p.regular, D); assertEquals(150.0, p.overtime, D); assertEquals(950.0, p.total, D)
        assertEquals(1200.0, OvertimePay.pay(20.0, 40.0, 10.0, 2.0)!!.total, D)
        assertEquals(925.0, OvertimePay.pay(10.0, 80.0, 10.0, 1.25)!!.total, D)
        assertEquals(800.0, OvertimePay.pay(20.0, 40.0, 0.0, 1.5)!!.total, D)
        assertNull(OvertimePay.pay(20.0, 40.0, 5.0, 0.5))
        assertNull(OvertimePay.pay(-1.0, 40.0, 5.0, 1.5))
    }

    @Test fun timesheetMinutes() {
        assertEquals(450, Timesheet.minutes(Timesheet.Entry(9 * 60, 17 * 60, 30)))
        assertEquals(480, Timesheet.minutes(Timesheet.Entry(22 * 60, 6 * 60, 0)))
        assertEquals(0, Timesheet.minutes(Timesheet.Entry(9 * 60, 9 * 60 + 20, 60)))
        assertEquals("7 h 30 min", Timesheet.hm(450)); assertEquals("8 h", Timesheet.hm(480)); assertEquals("20 min", Timesheet.hm(20))
        assertEquals("09:05", Timesheet.clock(545))
        assertEquals(15.0, Timesheet.pay(90, 10.0)!!, D)
        assertNull(Timesheet.pay(90, null))
    }

    @Test fun timesheetCapsAndTotals() {
        val mon = Timesheet.monday(LocalDate.of(2026, 12, 23))
        assertEquals(LocalDate.of(2026, 12, 21), mon)
        var s = Timesheet.empty(mon, "12.5")
        repeat(5) { s = Timesheet.add(s, 2, Timesheet.Entry(8 * 60, 9 * 60, 0)) }
        assertEquals(3, s.days[2].size)
        s = Timesheet.add(s, 0, Timesheet.Entry(9 * 60, 17 * 60, 30))
        assertEquals(450, Timesheet.dayMinutes(s.days[0]))
        assertEquals(450 + 180, Timesheet.weekMinutes(s))
        assertSame(s, Timesheet.add(s, 7, Timesheet.Entry(1, 2, 0)))
        assertSame(s, Timesheet.add(s, 1, Timesheet.Entry(2000, 2, 0)))
        s = Timesheet.remove(s, 2, 0)
        assertEquals(2, s.days[2].size)
    }

    private fun assertSame(a: Any, b: Any) = assertTrue(a === b)

    @Test fun timesheetSavesCurrentWeekOnly() {
        val mon = LocalDate.of(2026, 12, 21)
        var s = Timesheet.empty(mon, "15")
        s = Timesheet.add(s, 4, Timesheet.Entry(600, 900, 15))
        val text = Timesheet.write(s)
        assertEquals(s, Timesheet.read(text, mon))
        val next = Timesheet.read(text, mon.plusDays(7))
        assertEquals(0, Timesheet.weekMinutes(next)); assertEquals("15", next.rate); assertEquals(mon.plusDays(7).toString(), next.week)
        assertEquals(0, Timesheet.weekMinutes(Timesheet.read("junk\n\u0000", mon)))
        assertEquals(0, Timesheet.weekMinutes(Timesheet.read("", mon)))
        val bad = "w\t$mon\t\ne\tx\t1\t2\t3\ne\t1\t2\ne\t1\t99999\t2\t0"
        assertEquals(0, Timesheet.weekMinutes(Timesheet.read(bad, mon)))
    }

    @Test fun stackedDiscounts() {
        val r = StackedDiscount.apply(100.0, listOf(20.0, 10.0))!!
        assertEquals(72.0, r.finalPrice, D); assertEquals(28.0, r.saved, D); assertEquals(28.0, r.effectivePercent, D)
        val three = StackedDiscount.apply(200.0, listOf(50.0, 50.0, 50.0))!!
        assertEquals(25.0, three.finalPrice, D); assertEquals(87.5, three.effectivePercent, D)
        assertEquals(200.0, StackedDiscount.apply(200.0, emptyList())!!.finalPrice, D)
        assertEquals(0.0, StackedDiscount.apply(50.0, listOf(100.0))!!.finalPrice, D)
        assertEquals(50.0, StackedDiscount.apply(50.0, listOf(-10.0))!!.finalPrice, D)
        assertEquals(StackedDiscount.apply(100.0, listOf(10.0, 10.0, 10.0))!!.finalPrice, StackedDiscount.apply(100.0, listOf(10.0, 10.0, 10.0, 90.0))!!.finalPrice, D)
        assertNull(StackedDiscount.apply(0.0, listOf(10.0)))
    }

    @Test fun fxBothWaysAndPairs() {
        assertEquals(108.0, FxPairs.forward(100.0, 1.08)!!, D)
        assertEquals(100.0, FxPairs.backward(108.0, 1.08)!!, D)
        assertNull(FxPairs.forward(1.0, 0.0))
        assertEquals("USDX", FxPairs.code(" us1d-x ")); assertEquals("ABCDE", FxPairs.code("abcdefg"))
        var l = emptyList<FxPairs.Pair>()
        for (i in 1..8) l = FxPairs.add(l, FxPairs.Pair("A" + ('A' + i), "EUR", 1.0 + i))
        assertEquals(FxPairs.MAX, l.size)
        l = FxPairs.add(l, FxPairs.Pair(l.last().from, "EUR", 9.5))
        assertEquals(FxPairs.MAX, l.size); assertEquals(9.5, l.last().rate, D)
        assertEquals(l.size, l.map { it.from to it.to }.toSet().size)
        assertEquals(l, FxPairs.read(FxPairs.write(l)))
        assertSame(l, FxPairs.add(l, FxPairs.Pair("USD", "EUR", 0.0)))
        assertTrue(FxPairs.read("USD\tEUR\tabc\nUSD\tEUR").isEmpty())
    }

    @Test fun subscriptions() {
        val l = listOf(
            SubList.Sub("Music", 10.0, SubList.Cycle.Month),
            SubList.Sub("Cloud", 120.0, SubList.Cycle.Year),
            SubList.Sub("Paper", 2.0, SubList.Cycle.Week),
        )
        assertEquals(10.0 + 10.0 + 2.0 * 52 / 12, SubList.monthly(l), D)
        assertEquals(120.0 + 120.0 + 104.0, SubList.yearly(l), D)
        assertEquals(listOf("Cloud", "Music", "Paper"), SubList.sorted(l).map { it.name })
        assertEquals(l.toSet(), SubList.read(SubList.write(l)).toSet())
        var big = emptyList<SubList.Sub>()
        repeat(60) { big = SubList.add(big, SubList.Sub("S$it", 1.0, SubList.Cycle.Month)) }
        assertEquals(SubList.MAX, big.size)
        assertSame(big, SubList.add(big, SubList.Sub("X", 1.0, SubList.Cycle.Month)))
        assertTrue(SubList.add(emptyList(), SubList.Sub("  ", 1.0, SubList.Cycle.Month)).isEmpty())
        assertTrue(SubList.add(emptyList(), SubList.Sub("A", -1.0, SubList.Cycle.Month)).isEmpty())
        assertEquals(1, SubList.read("A\tB\t1.5\t0\nbad\nA\t5\t9\nA\t5\t1").size)
        assertEquals("A B", SubList.read(SubList.write(listOf(SubList.Sub("A\tB", 3.0, SubList.Cycle.Week)))).single().name)
    }

    @Test fun rentAddsUp() {
        assertEquals(listOf(50_000L, 50_000L), RentShare.split(100_000, listOf(1.0, 1.0), RentShare.Mode.Equal))
        assertEquals(listOf(33_334L, 33_333L, 33_333L), RentShare.split(100_000, listOf(1.0, 1.0, 1.0), RentShare.Mode.Equal))
        assertEquals(listOf(60_000L, 40_000L), RentShare.split(100_000, listOf(15.0, 10.0), RentShare.Mode.Room))
        assertEquals(listOf(50_000L, 50_000L), RentShare.split(100_000, listOf(15.0, 15.0), RentShare.Mode.Income))
        assertEquals(listOf(50_000L, 50_000L), RentShare.split(100_000, listOf(0.0, 0.0), RentShare.Mode.Income))
        assertEquals(listOf(50_000L, 50_000L), RentShare.split(100_000, listOf(-3.0, 4.0), RentShare.Mode.Room))
        assertEquals(listOf(100_000L), RentShare.split(100_000, listOf(7.0), RentShare.Mode.Room))
        assertTrue(RentShare.split(100, emptyList(), RentShare.Mode.Equal).isEmpty())
        val rnd = java.util.Random(3)
        repeat(200) {
            val n = 1 + rnd.nextInt(8)
            val total = rnd.nextInt(500_000).toLong()
            val w = List(n) { 1 + rnd.nextInt(40).toDouble() }
            val r = RentShare.split(total, w, RentShare.Mode.Room)
            assertEquals(total, r.sum())
            assertTrue(r.all { it >= 0 })
            for (i in 0 until n) for (j in 0 until n) if (w[i] > w[j]) assertTrue(r[i] >= r[j])
        }
    }

    @Test fun netWorth() {
        val l = NetWorthSum.add(NetWorthSum.add(emptyList(), NetWorthSum.Line(false, "Savings", 5000.0)), NetWorthSum.Line(true, "Card", 1200.5))
        assertEquals(5000.0, NetWorthSum.assets(l), D); assertEquals(1200.5, NetWorthSum.debts(l), D); assertEquals(3799.5, NetWorthSum.total(l), D)
        assertEquals(l, NetWorthSum.read(NetWorthSum.write(l)))
        assertEquals(-10.0, NetWorthSum.total(listOf(NetWorthSum.Line(true, "A", 10.0))), D)
        var big = emptyList<NetWorthSum.Line>()
        repeat(60) { big = NetWorthSum.add(big, NetWorthSum.Line(it % 2 == 0, "L$it", 1.0)) }
        assertEquals(NetWorthSum.MAX, big.size)
        assertEquals(NetWorthSum.MAX, NetWorthSum.read(NetWorthSum.write(big)).size)
        assertTrue(NetWorthSum.read("X\ta\t1\nA\t\t1\nA\ta\t-1\nA\ta").isEmpty())
    }

    private fun loanMonths(b: Double, yearly: Double, pay: Double): Double {
        val r = yearly / 1200
        return -Math.log(1 - r * b / pay) / Math.log(1 + r)
    }

    @Test fun payoffSingleDebtMatchesTheLoanFormula() {
        for ((b, rate, n) in listOf(Triple(10_000.0, 6.0, 36), Triple(2500.0, 19.9, 24), Triple(150_000.0, 4.5, 240))) {
            val r = rate / 1200
            val pmt = b * r / (1 - (1 + r).pow(-n))
            for (m in DebtPayoff.Method.values()) {
                val res = DebtPayoff.run(listOf(DebtPayoff.Debt(b, rate, pmt)), 0.0, m)
                assertTrue(res.finished)
                assertEquals(n, res.months)
                assertEquals(pmt * n - b, res.interest, 0.05)
                assertEquals(listOf(0), res.order)
            }
        }
        // A payment that is not the exact one: the formula gives the months (rounded up).
        val res = DebtPayoff.run(listOf(DebtPayoff.Debt(5000.0, 12.0, 200.0)), 0.0, DebtPayoff.Method.Snowball)
        assertEquals(Math.ceil(loanMonths(5000.0, 12.0, 200.0)).toInt(), res.months)
        val paid = 200.0 * (res.months - 1)
        // The last payment is smaller: total paid = balance + interest.
        assertTrue(paid < 5000.0 + res.interest)
    }

    @Test fun payoffMethods() {
        val debts = listOf(DebtPayoff.Debt(500.0, 5.0, 25.0), DebtPayoff.Debt(5000.0, 24.0, 100.0), DebtPayoff.Debt(1500.0, 12.0, 40.0))
        val snow = DebtPayoff.run(debts, 150.0, DebtPayoff.Method.Snowball)
        val aval = DebtPayoff.run(debts, 150.0, DebtPayoff.Method.Avalanche)
        assertTrue(snow.finished && aval.finished)
        assertTrue(aval.interest <= snow.interest + 0.01)
        assertEquals(0, snow.order.first()); assertEquals(1, snow.order.last())
        assertEquals(setOf(0, 1, 2), aval.order.toSet())
        val none = DebtPayoff.run(debts, 0.0, DebtPayoff.Method.Snowball)
        assertTrue(none.months > snow.months)
        assertTrue(none.interest > snow.interest)
        assertEquals(0, DebtPayoff.run(emptyList(), 50.0, DebtPayoff.Method.Avalanche).months)
        assertEquals(0, DebtPayoff.run(listOf(DebtPayoff.Debt(0.0, 10.0, 0.0)), 0.0, DebtPayoff.Method.Avalanche).months)
    }

    @Test fun payoffIsCapped() {
        val never = DebtPayoff.run(listOf(DebtPayoff.Debt(10_000.0, 30.0, 50.0)), 0.0, DebtPayoff.Method.Avalanche)
        assertFalse(never.finished); assertEquals(DebtPayoff.MAX_MONTHS, never.months)
        val zero = DebtPayoff.run(listOf(DebtPayoff.Debt(1000.0, 0.0, 100.0)), 0.0, DebtPayoff.Method.Snowball)
        assertEquals(10, zero.months); assertEquals(0.0, zero.interest, D)
        val nothing = DebtPayoff.run(listOf(DebtPayoff.Debt(1000.0, 0.0, 0.0)), 0.0, DebtPayoff.Method.Snowball)
        assertFalse(nothing.finished)
    }

    @Test fun goalMonths() {
        assertEquals(10, GoalDate.months(1000.0, 0.0, 100.0, 0.0))
        assertEquals(5, GoalDate.months(1000.0, 500.0, 100.0, 0.0))
        assertEquals(0, GoalDate.months(1000.0, 1000.0, 0.0, 0.0))
        assertNull(GoalDate.months(1000.0, 0.0, 0.0, 0.0))
        assertNull(GoalDate.months(0.0, 0.0, 10.0, 0.0))
        assertEquals(25, GoalDate.months(10_000.0, 0.0, 400.0, 0.0)); assertTrue(GoalDate.months(10_000.0, 0.0, 400.0, 12.0)!! < 25)
        assertEquals(YearMonth.of(2027, 2), GoalDate.reach(YearMonth.of(2026, 12), 2))
        assertEquals(YearMonth.of(2029, 12), GoalDate.reach(YearMonth.of(2026, 12), 36))
    }

    @Test fun goalMonthlyNeededReachesTheGoal() {
        for ((goal, saved, rate, n) in listOf(listOf(10_000.0, 500.0, 4.0, 24.0), listOf(5000.0, 0.0, 0.0, 10.0), listOf(20_000.0, 3000.0, 7.5, 60.0))) {
            val months = n.toInt()
            val need = GoalDate.monthlyNeeded(goal, saved, rate, months)!!
            assertEquals(months, GoalDate.months(goal, saved, need + 0.005, rate))
            if (need > 1) assertTrue(GoalDate.months(goal, saved, need - 1.0, rate)!! > months)
        }
        assertEquals(0.0, GoalDate.monthlyNeeded(100.0, 500.0, 3.0, 12)!!, D)
        assertNull(GoalDate.monthlyNeeded(100.0, 5.0, 3.0, 0))
        assertEquals(3, GoalDate.monthsBetween(LocalDate.of(2026, 12, 21), LocalDate.of(2027, 3, 1)))
        assertEquals(0, GoalDate.monthsBetween(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 1, 1)))
    }

    @Test fun cashFormat() {
        assertEquals("1,234.50", cash(1234.5, Locale.US)); assertEquals("0.00", cash(-0.001, Locale.US)); assertEquals("-5.00", cash(-5.0, Locale.US))
    }
}
