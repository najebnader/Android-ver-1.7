package com.example.solver

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection

val powers = mapOf(
    "Linear" to "2x + 6 = 0",
    "x on both sides" to "5x - 3 = 2x + 9",
    "Quadratic" to "x^2 - 5x + 6 = 0",
    "One root" to "x^2 - 6x + 9 = 0",
    "Imaginary roots" to "x^2 + 2x + 5 = 0",
    "Cubic" to "x^3 - 6x^2 + 11x - 6 = 0",
    "Fourth degree" to "x^4 - 5x^2 + 4 = 0",
    "Fraction" to "1/x = 4"
)

val others = mapOf(
    "Exponential" to "e^(2x) - 3e^x + 2 = 0",
    "Power of 2" to "2^x = 8",
    "Logarithm" to "ln(x) = 1",
    "Logarithm of base 10" to "2log(x) = 1",
    "Square root" to "sqrt(x+5) = x - 1",
    "Cube root" to "x^(1/3) = 2",
    "Absolute value" to "abs(x^2-4) = 3"
)

val angles = mapOf(
    "Sine" to "sin(x) = 0.5",
    "Cosine" to "2cos(x) = 1",
    "Tangent" to "tan(x) = 1",
    "Sine and cosine" to "3sin(x) + 4cos(x) = 2",
    "Sine squared" to "2sin(x)^2 - 3sin(x) + 1 = 0",
    "Inverse tangent" to "atan(x) = 1",
    "Mixed with x" to "cos(x) = 0.5x"
)

val lines = mapOf(
    "One point" to "x + y = 5, x - y = 1",
    "Fractions" to "2x + 3y = 7, 4x - y = 2",
    "Equal to y" to "y = 2x - 1, y = -x + 5",
    "Vertical line" to "x = 3, x + 2y = 7",
    "Parallel lines" to "2x + y = 4, 2x + y = 1",
    "The same line" to "x + 2y = 4, 2x + 4y = 8"
)

val curves = mapOf(
    "Line and parabola" to "y = x^2, y = x + 2",
    "Sum and product" to "x + y = 5, x*y = 6",
    "Line and circle" to "x^2 + y^2 = 25, y = x + 1",
    "Line touches circle" to "x^2 + y^2 = 25, 3x + 4y = 25",
    "Two circles" to "x^2 + y^2 = 25, (x-6)^2 + y^2 = 25",
    "Two parabolas" to "y = x^2, x = y^2",
    "Ellipse and hyperbola" to "x^2/9 + y^2/4 = 1, x^2 - y^2 = 1"
)

val mixed = mapOf(
    "Sine and line" to "y = sin(x), y = 0.5x",
    "Cosine and parabola" to "y = cos(x), y = x^2",
    "Exponential and line" to "y = e^x, y = x + 2",
    "Logarithm and line" to "y = ln(x), y = x - 2",
    "Root and line" to "y = sqrt(x+4), x + y = 2",
    "Absolute value" to "y = abs(x-1), x + 2y = 7"
)

val flats = mapOf(
    "One point" to "x + y + z = 6, 2x - y + z = 3, x + 2y - z = 2",
    "Fractions" to "2x + y - z = 1, x - 3y + 2z = 4, 3x + y + z = 5",
    "Easy steps" to "x + y + z = 6, y + z = 5, z = 3",
    "Two letters each" to "x + y = 3, y + z = 5, x + z = 4",
    "A line of solutions" to "x + y + z = 6, x - y = 0, 2x + z = 6",
    "Parallel planes" to "x + y + z = 1, x + y + z = 4, x - y = 0",
    "No common point" to "x + y = 2, y + z = 3, x - z = 4",
    "The same plane" to "x + y + z = 2, 2x + 2y + 2z = 4, 3x + 3y + 3z = 6"
)

val surfaces = mapOf(
    "Sphere and two planes" to "x^2 + y^2 + z^2 = 14, x + y + z = 6, x - y = -1",
    "Plane touches sphere" to "x^2 + y^2 + z^2 = 3, x + y + z = 3, x = y",
    "Three spheres" to "x^2 + y^2 + z^2 = 9, (x-2)^2 + y^2 + z^2 = 9, x^2 + (y-2)^2 + z^2 = 9",
    "Cylinder" to "x^2 + y^2 = 4, z = x, y = 1",
    "Bowl and planes" to "z = x^2 + y^2, z = 4, y = x",
    "Sum squares product" to "x + y + z = 6, x^2 + y^2 + z^2 = 14, x*y*z = 6",
    "Three products" to "x*y = 2, y*z = 6, x*z = 3"
)

val calculations = mapOf(
    "Product" to "(3+4i)*(1-2i)",
    "Division" to "(2+i)/(1-i)",
    "Power" to "(1+i)^3",
    "Root of a negative" to "sqrt(-9)",
    "Euler" to "e^(i*pi)",
    "Polar form" to "2∠60 + 3∠-30",
    "i to the power i" to "i^i"
)

val withZ = mapOf(
    "Linear" to "(2+i)*z = 5 - 5i",
    "Quadratic" to "z^2 + 2z + 5 = 0",
    "Square root" to "z^2 = 3 + 4i",
    "i inside" to "z^2 - (3+i)*z + 2 + 2i = 0",
    "Cube roots" to "z^3 = 8",
    "Six roots of 1" to "z^6 = 1",
    "Fourth degree" to "z^4 + 3z^2 - 4 = 0",
    "Exponential" to "e^z = -1",
    "Sine" to "sin(z) = 2"
)

val symbols = mapOf(
    "Conjugate" to "z + 2z\u0304 = 3 + i",
    "Square and conjugate" to "z^2 = z\u0304",
    "Circle" to "|z-1| = 2",
    "Line" to "|z| = |z-2-2i|",
    "Ellipse" to "|z-2| + |z+2| = 6",
    "Real part" to "Re(z) = 2",
    "Imaginary part" to "Im(z^2) = 4",
    "Angle" to "arg(z) = pi/4"
)

val basic = mapOf(
    "Power" to "x^2",
    "Many terms" to "3x^2 - 4x + 1",
    "Fraction" to "1/x",
    "Root" to "sqrt(x)",
    "Sine" to "sin(x)",
    "Cosine" to "cos(2x)",
    "Exponential" to "e^(3x)",
    "Logarithm" to "ln(x)"
)

val methods = mapOf(
    "Substitution" to "2x*cos(x^2)",
    "By parts" to "x*e^x",
    "Partial fractions" to "1/(x^2-4)",
    "Inverse tangent" to "1/(x^2+4)",
    "Trigonometric" to "sin(x)^2",
    "Root of a square" to "sqrt(4-x^2)"
)

val areas = mapOf(
    "Power" to "x^2, 0, 3",
    "Sine" to "sin(x), 0, pi",
    "Half circle" to "sqrt(4-x^2), -2, 2",
    "Up to infinity" to "e^(-x), 0, inf",
    "No finite area" to "1/x, 0, 1"
)

val inverses = mapOf(
    "Line" to "2x+6",
    "Square" to "x^2-4",
    "Fraction" to "(2x+1)/(x-3)",
    "Root" to "sqrt(x+4)",
    "Exponential" to "e^(2x)+1",
    "Logarithm" to "ln(x)+2",
    "Sine" to "2sin(x)",
    "Tangent" to "tan(x)"
)

val pairs = mapOf(
    "f and g together" to "x^2, x+2",
    "Compose" to "x^2+1, 2x, f(g(x))",
    "Value" to "x^2+1, 2x, f(g(3))",
    "Meeting points" to "x^2+1, 2x+4, f(x)=g(x)",
    "Inverse value" to "2x+6, , f^-1(10)"
)

val firstOrder = mapOf(
    "Direct" to "y'=2x",
    "Linear" to "y'+2y=e^x",
    "Separable" to "y'=2x*y",
    "Homogeneous" to "y'=(x^2+y^2)/(x*y)",
    "Bernoulli" to "y'+y=x*y^3"
)

val secondOrder = mapOf(
    "Direct" to "y''=6x",
    "Waves" to "y''+4y=0",
    "Two exponentials" to "y''-5y'+6y=0",
    "Repeated root" to "y''+2y'+y=0",
    "Damped waves" to "y''+2y'+5y=0",
    "With a right side" to "y''+y=sin(x)",
    "Euler" to "x^2*y''-2y=0"
)

val withStart = mapOf(
    "Growth" to "y'=0.5y, 0, 2",
    "Cooling" to "y'=-0.5(y-20), 0, 90",
    "Logistic" to "y'=y*(1-y), 0, 0.1",
    "Falling body" to "y''=-9.8, 0, 100, 0",
    "Spring" to "y''+0.5y'+4y=0, 0, 1, 0",
    "Pendulum" to "y''+sin(y)=0, 0, 1, 0",
    "No formula" to "y'=x-y^2, 0, 1"
)

val special = mapOf(
    "Distance with a root" to Ready("Distance", "1 1 3 2"),
    "Outside the two points" to Ready("Section formula", "0 0 2 1 2 -1"),
    "Vertical line" to Ready("Slope of a line", "2 1 2 5"),
    "Flat line" to Ready("Slope of a line", "1 3 5 3"),
    "Line that goes down" to Ready("Equation of a line", "-1/2 3"),
    "Lines at 90°" to Ready("Angle between two lines", "2 -1/2"),
    "Perpendicular lines" to Ready("Parallel and perpendicular", "2 1 -1/2 3"),
    "Lines that only cross" to Ready("Parallel and perpendicular", "1 0 -2 3"),
    "Point on the line" to Ready("Distance of a point from a line", "1 2 1 1 -3"),
    "Three points on one line" to Ready("Area of a triangle", "0 0 2 1 4 2")
)

val matrixMenus = listOf(
    "A and B" to mapOf(
        "Add" to "A + B | 2 1; 0 3 | 1 2; 2 1",
        "Subtract" to "A − B | 4 1; 1 3 | 1 2; -1 1",
        "Multiply" to "A × B | 2 1; 1 3 | 1 -1; 2 1",
        "Divide" to "A ÷ B | 4 7; 2 6 | 1 2; 1 1",
        "Multiply different sizes" to "A × B | 1 2 3; 4 5 6 | 7 8; 9 10; 11 12",
        "Row times column" to "A × B | 1 2 3 | 4; 5; 6",
        "Turn by 90°" to "A × B | 0 -1; 1 0 | 3 1; 1 2",
        "Divide by a number" to "A ÷ B | 4 8; 6 2 | 2",
        "Multiply 3 × 3" to "A × B | 1 0 1; 0 2 0; 1 0 2 | 2 1 0; 0 1 1; 1 0 1",
        "Divide 3 × 3" to "A ÷ B | 3 1 2; 1 4 1; 2 1 3 | 1 1 0; 0 1 1; 1 0 1",
        "Cannot divide" to "A ÷ B | 1 2; 3 4 | 1 2; 2 4"
    ),
    "One matrix" to mapOf(
        "Determinant" to "det A | 3 1; 1 2",
        "Determinant 3 × 3" to "det A | 2 0 1; 1 3 0; 0 1 2",
        "Determinant 4 × 4" to "det A | 1 2 0 1; 0 1 3 0; 2 0 1 1; 1 1 0 2",
        "Inverse" to "A⁻¹ | 2 1; 5 3",
        "Inverse 3 × 3" to "A⁻¹ | 2 1 0; 1 2 1; 0 1 2",
        "No inverse" to "A⁻¹ | 1 2; 2 4",
        "Transpose" to "Aᵀ | 1 2 3; 4 5 6",
        "Square of A" to "A² | 1 1; -1 2",
        "Rank" to "Rank | 1 2 3; 2 4 6; 1 0 1",
        "Eigenvalues λ" to "λ | 2 1; 1 2",
        "Eigenvalues 3 × 3" to "λ | 2 0 0; 0 3 4; 0 4 9",
        "Imaginary eigenvalues" to "λ | 0 -1; 1 0"
    ),
    "Types" to mapOf(
        "Row" to "Type | 1 2 3 4",
        "Column" to "Type | 1; 2; 3",
        "Rectangular" to "Type | 1 2 3; 4 5 6",
        "Square" to "Type | 1 2 3; 4 5 6; 7 8 9",
        "Zero" to "Type | 0 0 0; 0 0 0; 0 0 0",
        "Identity" to "Type | 1 0 0; 0 1 0; 0 0 1",
        "Diagonal" to "Type | 1 0 0; 0 2 0; 0 0 3",
        "Scalar" to "Type | 4 0 0; 0 4 0; 0 0 4",
        "Upper triangular" to "Type | 1 2 3; 0 4 5; 0 0 6",
        "Lower triangular" to "Type | 1 0 0; 2 3 0; 4 5 6",
        "Symmetric" to "Type | 1 2 3; 2 4 5; 3 5 6",
        "Skew-symmetric" to "Type | 0 2 -3; -2 0 4; 3 -4 0"
    )
)

@Composable
fun Menu(title: String, items: List<String>, picture: @Composable ((String) -> Unit)? = null, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text("$title ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (item in items) {
                DropdownMenuItem(
                    text = {
                        val shown = item.replace(":  ", ":\n").replace(", , ", ", ")
                        Text(shown, style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Left))
                    },
                    leadingIcon = if (picture == null) null else ({ picture(item) }),
                    onClick = {
                        open = false
                        onPick(item)
                    }
                )
            }
        }
    }
}
