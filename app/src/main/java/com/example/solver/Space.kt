package com.example.solver

import kotlin.math.*

class Spot(val x: Double, val y: Double, val z: Double) {
    val size get() = sqrt(x * x + y * y + z * z)
    operator fun plus(b: Spot) = Spot(x + b.x, y + b.y, z + b.z)
    operator fun minus(b: Spot) = Spot(x - b.x, y - b.y, z - b.z)
    operator fun times(k: Double) = Spot(x * k, y * k, z * k)
    infix fun dot(b: Spot) = x * b.x + y * b.y + z * b.z
    infix fun cross(b: Spot) = Spot(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x)
}

fun interface Space {
    fun at(x: Double, y: Double, z: Double): Double
}

fun space(e: Node): Space = when (e) {
    is X -> Space { x, _, _ -> x }
    is Letter -> if (e.name == 'y') Space { _, y, _ -> y } else Space { _, _, z -> z }
    is Num -> Space { _, _, _ -> e.value }
    is Call -> {
        val f = functions.getValue(e.name)
        val a = space(e.a)
        Space { x, y, z -> f(a.at(x, y, z)) }
    }
    is Op -> {
        val a = space(e.a)
        val b = space(e.b)
        when (e.sign) {
            '+' -> Space { x, y, z -> a.at(x, y, z) + b.at(x, y, z) }
            '-' -> Space { x, y, z -> a.at(x, y, z) - b.at(x, y, z) }
            '*' -> Space { x, y, z -> a.at(x, y, z) * b.at(x, y, z) }
            '/' -> Space { x, y, z -> a.at(x, y, z) / b.at(x, y, z) }
            else -> Space { x, y, z -> a.at(x, y, z).pow(b.at(x, y, z)) }
        }
    }
}

class Surface(val f: Space, val across: Spot?, val level: Double, val number: Int)
class Box(val middle: Spot, val half: Double) {
    fun holds(p: Spot) = maxOf(abs(p.x - middle.x), abs(p.y - middle.y), abs(p.z - middle.z)) <= half
}
class Scene(
    val surfaces: List<Surface>,
    val dots: List<Spot>,
    val line: Pair<Spot, Spot>?,
    val box: Box,
    val solids: List<Patch> = listOf(),
    val sticks: List<Stick> = listOf()
)

class Patch(val points: List<Spot>, val number: Int, val across: Spot? = null, val level: Double = 0.0)

fun cut(points: List<Spot>, across: Spot, level: Double, side: Double): List<Spot> {
    val list = mutableListOf<Spot>()
    for ((n, p) in points.withIndex()) {
        val q = points[(n + 1) % points.size]
        val a = ((across dot p) - level) * side
        val b = ((across dot q) - level) * side
        if (a >= 0) list += p
        if (a > 0 && b < 0 || a < 0 && b > 0) list += p + (q - p) * (a / (a - b))
    }
    return list
}

fun sheet(across: Spot, level: Double, box: Box): List<Spot> {
    val n = across * (1 / across.size)
    val start = box.middle - n * ((n dot box.middle) - level / across.size)
    val u = (n cross (if (abs(n.z) < 0.9) Spot(0.0, 0.0, 1.0) else Spot(1.0, 0.0, 0.0))).let { it * (4 * box.half / it.size) }
    val v = n cross u
    var points = listOf(start + u + v, start - u + v, start - u - v, start + u - v)
    for (side in listOf(1.0, -1.0)) for (axis in axes) {
        points = cut(points, axis, (axis dot box.middle) - side * box.half, side)
    }
    return points
}

val axes = listOf(Spot(1.0, 0.0, 0.0), Spot(0.0, 1.0, 0.0), Spot(0.0, 0.0, 1.0))

fun partsOf(scene: Scene, box: Box, slices: Int, cells: Int): List<Patch> {
    val list = scene.solids.toMutableList()
    val (x, y, z) = listOf(box.middle.x, box.middle.y, box.middle.z)
    val h = box.half
    for (s in scene.surfaces) {
        if (s.across != null) {
            val points = sheet(s.across, s.level, box)
            if (points.size > 2) list += Patch(points, s.number, s.across, s.level)
            continue
        }
        for (k in 0 until slices) {
            val move = h * ((2 * k + 1.0) / slices - 1)
            for (p in outline({ a, b -> s.f.at(a, b, z + move) }, View(x - h, x + h, y - h, y + h), cells, cells))
                list += Patch(listOf(Spot(p.x1, p.y1, z + move), Spot(p.x2, p.y2, z + move)), s.number)
            for (p in outline({ a, b -> s.f.at(x + move, a, b) }, View(y - h, y + h, z - h, z + h), cells, cells))
                list += Patch(listOf(Spot(x + move, p.x1, p.y1), Spot(x + move, p.x2, p.y2)), s.number)
        }
    }
    return list
}

fun fromFarToNear(parts: List<Patch>, eye: Spot): List<Patch> {
    val first = parts.firstOrNull { it.across != null } ?: return parts.sortedBy { (it.points[0] + it.points[1]) dot eye }
    val across = first.across!!
    val near = mutableListOf<Patch>()
    val far = mutableListOf<Patch>()
    val side = if ((across dot eye) >= 0) 1.0 else -1.0
    val small = 1e-9 * (across.size + abs(first.level))
    for (p in parts) {
        if (p === first) continue
        val places = p.points.map { ((across dot it) - first.level) * side }
        when {
            places.all { it >= -small } -> near += p
            places.all { it <= small } -> far += p
            p.across == null -> if (places.sum() > 0) near += p else far += p
            else -> {
                near += Patch(cut(p.points, across, first.level, side), p.number, p.across, p.level)
                far += Patch(cut(p.points, across, first.level, -side), p.number, p.across, p.level)
            }
        }
    }
    return fromFarToNear(far, eye) + first + fromFarToNear(near, eye)
}
