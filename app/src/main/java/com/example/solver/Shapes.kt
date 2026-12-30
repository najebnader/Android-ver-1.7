package com.example.solver

class Shape(names: String, laws: String, size: String, limits: String = "") {
    val names = names.split(", ").associate { it[0] to it.drop(2) }
    val laws = laws.split(", ")
    val size = size.split(", ").associate { it[0] to it.drop(2).toDouble() }
    val limits = limits.split(", ").filter { it != "" }
}

val flat = mapOf(
    "Square" to Shape("a Side, d Diagonal, P Perimeter, A Area",
        "P = 4*a, A = a^2, d^2 = 2*a^2", "a 4"),
    "Rectangle" to Shape("a Length, b Width, d Diagonal, P Perimeter, A Area",
        "P = 2*(a + b), A = a*b, d^2 = a^2 + b^2", "a 6, b 4"),
    "Triangle" to Shape("a Base, b Side 2, c Side 3, h Height on a, P Perimeter, A Area",
        "P = a + b + c, A = a*h/2, 16*A^2 = (a+b+c)*(a+b-c)*(a-b+c)*(b+c-a)", "a 6, b 5, c 4"),
    "Circle" to Shape("r Radius, d Diameter, P Circumference, A Area",
        "d = 2*r, P = 2*pi*r, A = pi*r^2", "r 3"),
    "Parallelogram" to Shape("a Base, b Slanted side, h Height, P Perimeter, A Area",
        "P = 2*(a + b), A = a*h", "a 6, b 4, h 3.4", "b - h"),
    "Rhombus" to Shape("a Side, p Diagonal 1, q Diagonal 2, P Perimeter, A Area",
        "P = 4*a, A = p*q/2, 4*a^2 = p^2 + q^2", "p 8, q 6"),
    "Trapezoid" to Shape("a Base 1, b Base 2, c Leg 1, d Leg 2, h Height, P Perimeter, A Area",
        "P = a + b + c + d, A = (a + b)*h/2, 4*(a-b)^2*h^2 = 4*(a-b)^2*c^2 - ((a-b)^2 + c^2 - d^2)^2",
        "a 9, b 4, c 5, d 4.472136", "c - h, d - h, P - a - b - 2*h"),
    "Circular sector" to Shape("r Radius, θ Angle (degrees), s Arc length, P Perimeter, A Area",
        "s = pi*r*θ/180, P = 2*r + s, A = pi*r^2*θ/360", "r 4, θ 70", "360 - θ")
)

val solid = mapOf(
    "Cube" to Shape("a Side, d Space diagonal, P Total edges, L Lateral area, S Total area, V Volume",
        "P = 12*a, L = 4*a^2, S = 6*a^2, V = a^3, d^2 = 3*a^2", "a 4"),
    "Cuboid" to Shape("a Length, b Width, c Height, d Diagonal, P Total edges, L Lateral area, S Total area, V Volume",
        "P = 4*(a + b + c), L = 2*c*(a + b), S = 2*(a*b + b*c + a*c), V = a*b*c, d^2 = a^2 + b^2 + c^2", "a 6, b 4, c 3"),
    "Cylinder" to Shape("r Radius, h Height, P Base perimeter, L Lateral area, S Total area, V Volume",
        "P = 2*pi*r, L = 2*pi*r*h, S = 2*pi*r*(r + h), V = pi*r^2*h", "r 3, h 6"),
    "Cone" to Shape("r Radius, h Height, s Slant height, P Base perimeter, L Lateral area, S Total area, V Volume",
        "s^2 = r^2 + h^2, P = 2*pi*r, L = pi*r*s, S = pi*r*(r + s), V = pi*r^2*h/3", "r 3, h 5"),
    "Sphere" to Shape("r Radius, d Diameter, P Great circle, S Surface area, V Volume",
        "d = 2*r, P = 2*pi*r, S = 4*pi*r^2, V = 4*pi*r^3/3", "r 3"),
    "Hemisphere" to Shape("r Radius, d Diameter, P Base perimeter, L Curved area, S Total area, V Volume",
        "d = 2*r, P = 2*pi*r, L = 2*pi*r^2, S = 3*pi*r^2, V = 2*pi*r^3/3", "r 3"),
    "Square pyramid" to Shape("a Base side, h Height, s Slant height, P Base perimeter, L Lateral area, S Total area, V Volume",
        "s^2 = h^2 + a^2/4, P = 4*a, L = 2*a*s, S = a^2 + 2*a*s, V = a^2*h/3", "a 5, h 6"),
    "Conical frustum" to Shape("R Large radius, r Small radius, h Height, s Slant height, P Both perimeters, L Lateral area, S Total area, V Volume",
        "s^2 = h^2 + (R - r)^2, P = 2*pi*(R + r), L = pi*(R + r)*s, S = pi*(R^2 + r^2) + pi*(R + r)*s, V = pi*h*(R^2 + R*r + r^2)/3",
        "R 4, r 2, h 5", "R - r")
)

val shapes = flat + solid
