package com.simoesctt.cttnssolver.problem

import kotlin.math.*

/**
 * Minimal expression evaluator for velocity-component formulas.
 * Grammar (precedence low → high):
 *     expr    := term (('+' | '-') term)*
 *     term    := power (('*' | '/') power)*
 *     power   := unary ('^' power)?          -- right-assoc
 *     unary   := ('-' | '+')? atom
 *     atom    := NUMBER | 'x' | 'y' | 'z' | 'pi' | 'e'
 *              | FUNC '(' expr ')'
 *              | '(' expr ')'
 *
 * Functions: sin cos tan exp log sqrt tanh sinh cosh abs
 * Coordinates x, y, z are in [0, 2π].
 */
class Formula private constructor(private val root: Node) {

    fun eval(x: Double, y: Double, z: Double): Double = root.eval(x, y, z)

    private sealed class Node {
        abstract fun eval(x: Double, y: Double, z: Double): Double
        class Num(val v: Double) : Node() { override fun eval(x: Double, y: Double, z: Double) = v }
        class Var(val name: Char) : Node() {
            override fun eval(x: Double, y: Double, z: Double) = when (name) {
                'x' -> x; 'y' -> y; else -> z
            }
        }
        class Unary(val op: Char, val a: Node) : Node() {
            override fun eval(x: Double, y: Double, z: Double): Double {
                val v = a.eval(x, y, z)
                return if (op == '-') -v else v
            }
        }
        class Bin(val op: Char, val l: Node, val r: Node) : Node() {
            override fun eval(x: Double, y: Double, z: Double): Double {
                val a = l.eval(x, y, z); val b = r.eval(x, y, z)
                return when (op) {
                    '+' -> a + b; '-' -> a - b; '*' -> a * b
                    '/' -> a / b; '^' -> a.pow(b)
                    else -> error("bad op $op")
                }
            }
        }
        class Call(val name: String, val arg: Node) : Node() {
            override fun eval(x: Double, y: Double, z: Double): Double {
                val v = arg.eval(x, y, z)
                return when (name) {
                    "sin" -> sin(v); "cos" -> cos(v); "tan" -> tan(v)
                    "exp" -> exp(v); "log" -> ln(v); "sqrt" -> sqrt(v)
                    "tanh" -> tanh(v); "sinh" -> sinh(v); "cosh" -> cosh(v)
                    "abs" -> abs(v)
                    else -> error("unknown function $name")
                }
            }
        }
    }

    companion object {
        fun parse(src: String): Formula {
            val p = Parser(src)
            val n = p.parseExpr()
            p.expectEnd()
            return Formula(n)
        }

        private class Parser(val s: String) {
            var i = 0
            fun peek() = if (i < s.length) s[i] else '\u0000'
            fun eat() = s[i++]
            fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }
            fun expectEnd() { skipWs(); require(i == s.length) { "unexpected '${peek()}' at $i" } }

            fun parseExpr(): Node {
                var left = parseTerm()
                skipWs()
                while (peek() == '+' || peek() == '-') {
                    val op = eat(); left = Node.Bin(op, left, parseTerm()); skipWs()
                }
                return left
            }
            fun parseTerm(): Node {
                var left = parsePower()
                skipWs()
                while (peek() == '*' || peek() == '/') {
                    val op = eat(); left = Node.Bin(op, left, parsePower()); skipWs()
                }
                return left
            }
            fun parsePower(): Node {
                val base = parseUnary()
                skipWs()
                if (peek() == '^') { eat(); return Node.Bin('^', base, parsePower()) }
                return base
            }
            fun parseUnary(): Node {
                skipWs()
                if (peek() == '-') { eat(); return Node.Unary('-', parseUnary()) }
                if (peek() == '+') { eat(); return Node.Unary('+', parseUnary()) }
                return parseAtom()
            }
            fun parseAtom(): Node {
                skipWs()
                val c = peek()
                if (c == '(') { eat(); val e = parseExpr(); skipWs(); require(eat() == ')'); return e }
                if (c.isDigit() || c == '.') return parseNumber()
                if (c.isLetter()) return parseIdent()
                error("unexpected '$c' at $i")
            }
            fun parseNumber(): Node {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                    i++
                    if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                    while (i < s.length && s[i].isDigit()) i++
                }
                return Node.Num(s.substring(start, i).toDouble())
            }
            fun parseIdent(): Node {
                val start = i
                while (i < s.length && (s[i].isLetterOrDigit())) i++
                val name = s.substring(start, i)
                skipWs()
                if (peek() == '(') {
                    eat(); val arg = parseExpr(); skipWs(); require(eat() == ')')
                    return Node.Call(name, arg)
                }
                return when (name) {
                    "x" -> Node.Var('x')
                    "y" -> Node.Var('y')
                    "z" -> Node.Var('z')
                    "pi" -> Node.Num(PI)
                    "e" -> Node.Num(E)
                    else -> error("unknown identifier '$name'")
                }
            }
        }
    }
}
