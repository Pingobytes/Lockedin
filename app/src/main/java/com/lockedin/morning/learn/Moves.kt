package com.lockedin.morning.learn

/** Break moves: a stick figure shows one stretch at a time. Each move goes from pose [a] to pose [b] and back. */
object Moves {
    /** Seconds of the eye rest. */
    const val EYES = 20

    /** A point of the figure: 0..1 of a square box, y down. */
    data class P(val x: Float, val y: Float)

    data class Pose(
        val head: P = P(.5f, .17f), val neck: P = P(.5f, .29f), val hip: P = P(.5f, .57f),
        val lShoulder: P = P(.43f, .31f), val rShoulder: P = P(.57f, .31f),
        val lElbow: P = P(.37f, .43f), val rElbow: P = P(.63f, .43f),
        val lHand: P = P(.35f, .56f), val rHand: P = P(.65f, .56f),
        val lKnee: P = P(.44f, .74f), val rKnee: P = P(.56f, .74f),
        val lFoot: P = P(.41f, .92f), val rFoot: P = P(.59f, .92f),
    ) {
        val all get() = listOf(head, neck, hip, lShoulder, rShoulder, lElbow, rElbow, lHand, rHand, lKnee, rKnee, lFoot, rFoot)
    }

    data class Move(val name: String, val how: String, val a: Pose, val b: Pose)

    private val stand = Pose()

    val ALL = listOf(
        Move("Reach up", "Lift your arms over your head. Then let them down slowly.",
            stand,
            Pose(head = P(.5f, .18f), lElbow = P(.38f, .19f), rElbow = P(.62f, .19f), lHand = P(.43f, .05f), rHand = P(.57f, .05f))),
        Move("Side bend", "Hold your arms up. Lean to one side, then to the other side.",
            Pose(head = P(.39f, .2f), neck = P(.43f, .31f), lShoulder = P(.37f, .35f), rShoulder = P(.5f, .31f),
                lElbow = P(.25f, .26f), rElbow = P(.47f, .15f), lHand = P(.2f, .14f), rHand = P(.32f, .08f)),
            Pose(head = P(.61f, .2f), neck = P(.57f, .31f), lShoulder = P(.5f, .31f), rShoulder = P(.63f, .35f),
                lElbow = P(.53f, .15f), rElbow = P(.75f, .26f), lHand = P(.68f, .08f), rHand = P(.8f, .14f))),
        Move("Shoulder lift", "Lift your shoulders to your ears. Hold, then let them drop.",
            stand,
            Pose(head = P(.5f, .19f), neck = P(.5f, .29f), lShoulder = P(.42f, .25f), rShoulder = P(.58f, .25f),
                lElbow = P(.36f, .37f), rElbow = P(.64f, .37f), lHand = P(.35f, .50f), rHand = P(.65f, .50f))),
        Move("Open chest", "Bring your hands together in front. Then open your arms wide.",
            Pose(lElbow = P(.38f, .44f), rElbow = P(.62f, .44f), lHand = P(.48f, .39f), rHand = P(.52f, .39f)),
            Pose(lElbow = P(.28f, .32f), rElbow = P(.72f, .32f), lHand = P(.13f, .27f), rHand = P(.87f, .27f))),
        Move("Neck tilt", "Tip your head to one side, then to the other side. Move slowly.",
            Pose(head = P(.43f, .19f)),
            Pose(head = P(.57f, .19f))),
        Move("Knee lifts", "March on the spot. Lift one knee, then the other knee.",
            Pose(lKnee = P(.39f, .63f), lFoot = P(.38f, .78f), rHand = P(.67f, .42f), rElbow = P(.66f, .42f), lHand = P(.33f, .53f)),
            Pose(rKnee = P(.61f, .63f), rFoot = P(.62f, .78f), lHand = P(.33f, .42f), lElbow = P(.34f, .42f), rHand = P(.67f, .53f))),
    )

    fun mix(a: P, b: P, t: Float) = P(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun mix(a: Pose, b: Pose, t: Float) = Pose(
        mix(a.head, b.head, t), mix(a.neck, b.neck, t), mix(a.hip, b.hip, t), mix(a.lShoulder, b.lShoulder, t), mix(a.rShoulder, b.rShoulder, t),
        mix(a.lElbow, b.lElbow, t), mix(a.rElbow, b.rElbow, t), mix(a.lHand, b.lHand, t), mix(a.rHand, b.rHand, t),
        mix(a.lKnee, b.lKnee, t), mix(a.rKnee, b.rKnee, t), mix(a.lFoot, b.lFoot, t), mix(a.rFoot, b.rFoot, t),
    )

    fun next(i: Int) = (i + 1) % ALL.size
}
