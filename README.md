<img src="docs/icon.png" width="110" alt="App icon: x = ? above a curve that crosses a line at two points">

# Equation Solver for Android V 2.0

An Android app that solves equations and draws the result. Written in Kotlin with Jetpack Compose.

## Download for Android

**[⬇ Download EquationSolver-2.0.apk](https://github.com/najebnader/Android-ver-1.7/raw/download/EquationSolver-2.0.apk)** (10 MB)

Open the file on your phone and press **Install**. It needs Android 7.0 or newer. The app is not from Google Play, so the phone first asks you to allow installing from your browser or file manager.

The version before it is still here: [EquationSolver-1.9.apk](https://github.com/najebnader/Android-ver-1.7/raw/download/EquationSolver-1.9.apk) and [its code](https://github.com/najebnader/Android-ver-1.7/tree/7d7a08c0d4840e95923fe286ca4856c90142b989).

## Pictures

| **Equations**<br><img src="docs/equations.png" width="200" alt="x^3 - 6x^2 + 11x - 6 = 0 with its curve and the solutions 1, 2 and 3"> | **Two equations**<br><img src="docs/two_equations.png" width="200" alt="A circle and a line that meet at (-4, -3) and (3, 4)"> | **Three equations**<br><img src="docs/three_equations.png" width="200" alt="Three planes in 3D that meet at (1, 2, 3)"> |
|:---:|:---:|:---:|
| **Matrices**<br><img src="docs/matrices.png" width="200" alt="Two 2 × 2 matrices, their product and a drawing of it"> | **Complex numbers**<br><img src="docs/complex_numbers.png" width="200" alt="The six solutions of z^6 = 1 on a circle"> | **Functions f, g**<br><img src="docs/functions.png" width="200" alt="A parabola and a line that meet at x = -1 and x = 3"> |
| **Integrals**<br><img src="docs/integrals.png" width="200" alt="The area under sin(x) from 0 to pi, which is 2"> | **Differential equations**<br><img src="docs/differential_equations.png" width="200" alt="The solution of y' = y(1 - y) with its slope field"> | **Geometry**<br><img src="docs/geometry.png" width="200" alt="A cylinder with r = 3 and h = 6, its areas and its volume"> |
| **Coordinate geometry:** distance<br><img src="docs/coordinate_distance.png" width="200" alt="The points (1, 2) and (5, 5), and the distance 5 between them"> | **Coordinate geometry:** angle<br><img src="docs/coordinate_angle.png" width="200" alt="Two lines with the slopes 3 and 1/2, and the angle 45° between them"> | **Coordinate geometry:** area<br><img src="docs/coordinate_triangle.png" width="200" alt="A triangle with the corners (1, 1), (5, 2) and (3, 6), and its area 9"> |

### More of the page Complex numbers

**1.** The keypad, with `z`, `i`, the conjugate `z̄` and the angle sign `∠`

<img src="docs/complex_1_keypad.png" width="300" alt="The keypad of the page Complex numbers">

**2.** A quadratic equation: `z^2 + 2z + 5 = 0`

<img src="docs/complex_2_quadratic.png" width="300" alt="The solutions -1 + 2i and -1 - 2i, with the steps">

**3.** The cube roots of 8: `z^3 = 8`

<img src="docs/complex_3_cube_roots.png" width="300" alt="Three solutions on a circle: 2, -1 + 1.73i and -1 - 1.73i">

**4.** The menu **Symbols**, with a drawing next to each example

<img src="docs/complex_4_symbols.png" width="300" alt="Eight examples: conjugate, circle, line, ellipse, real part, imaginary part, angle">

**5.** A power of a complex number: `(1+i)^3`

<img src="docs/complex_5_power.png" width="300" alt="The answer -2 + 2i with its size, angle and polar form">

The pictures were taken on a virtual phone.

## What it solves

| Page | Examples |
|---|---|
| Equations | `x^2 - 5x + 6 = 0`, `2^x = 8`, `sin(x) = 0.5` |
| Two equations | `x + y = 5, x - y = 1`, a line and a circle, two parabolas |
| Three equations | `x + y + z = 6, 2x - y + z = 3, x + 2y - z = 2`, a sphere and two planes, with a 3D drawing that a finger turns |
| Matrices | `A + B`, `A − B`, `A × B`, `A ÷ B`, determinant, inverse, transpose, rank, eigenvalues and 12 types of matrices, from 1 × 1 to 4 × 4, with exact fractions |
| Complex numbers | `(3+4i)*(1-2i)`, `z^3 = 8`, `\|z-1\| = 2` |
| Functions f, g | the inverse function, `f(g(x))`, where `f(x) = g(x)` |
| Integrals | `x*e^x`, the area under `x^2` from 0 to 3 |
| Differential equations | `y'+2y=e^x`, `y''+4y=0`, with or without a start value |
| Geometry | 8 plane shapes and 8 solids: sides, area, volume |
| Coordinate geometry | 10 formulas: distance, section formula, midpoint, slope, `y = mx + c`, point-slope form, angle between two lines, parallel and perpendicular lines, distance of a point from a line, area of a triangle. A finger moves the points on the drawing, and the answer changes with them |

Each page has its own keypad, so the phone keyboard is not needed. The equation pages, Matrices and Coordinate geometry also have menus of ready examples and a slider that changes any number, and the answer and the drawing change with it.

## Open and run

You need Android Studio. The app runs on Android 7.0 (API 24) or newer.

1. In Android Studio choose **File → New → Project from Version Control**.
2. Paste `https://github.com/najebnader/Android-ver-1.7.git` and click **Clone**.
3. Wait for Gradle to finish, then click **Run**.

To build the APK from a terminal (JDK 17 or newer and the Android SDK):

```bash
./gradlew :app:assembleDebug
```

The file is written to `app/build/outputs/apk/debug/app-debug.apk`.

The code is in `app/src/main/java/com/example/solver`.
