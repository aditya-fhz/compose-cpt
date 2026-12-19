package id.compose.cepat

sealed interface Expr
data class Lit(val value: Any?) : Expr
data class StrLit(val raw: String) : Expr
data class NameExpr(val id: String) : Expr
data class MemberExpr(val target: Expr, val name: String) : Expr
data class Arg(val name: String?, val value: Expr)
data class LambdaExpr(val params: List<String>, val body: List<Stmt>) : Expr
data class CallExpr(val target: Expr, val args: List<Arg>, val trailing: LambdaExpr?) : Expr
data class BinaryExpr(val op: String, val left: Expr, val right: Expr) : Expr
data class UnaryExpr(val op: String, val expr: Expr) : Expr
data class IndexExpr(val target: Expr, val index: Expr) : Expr
data class IfExpr(val cond: Expr, val thenBody: List<Stmt>, val elseBody: List<Stmt>) : Expr
data class WhenBranch(val conditions: List<Expr>?, val body: List<Stmt>)
data class WhenExpr(val subject: Expr?, val branches: List<WhenBranch>) : Expr

sealed interface Stmt
data class DeclStmt(val name: String, val mutable: Boolean, val init: Expr?, val isState: Boolean) : Stmt
data class AssignStmt(val name: String, val op: String, val value: Expr?) : Stmt
data class ExprStmt(val expr: Expr) : Stmt
data class ForStmt(val item: String, val iterable: Expr, val body: List<Stmt>) : Stmt
data class WhileStmt(val cond: Expr, val body: List<Stmt>) : Stmt
data class ReturnStmt(val expr: Expr?) : Stmt

data class Param(val name: String, val default: Expr?)
data class FunctionDef(
    val name: String,
    val params: List<Param>,
    val body: List<Stmt>,
    val isPreview: Boolean
)

data class Program(val functions: List<FunctionDef>) {
    val byName: Map<String, FunctionDef> = functions.associateBy { it.name }
    val entry: FunctionDef?
        get() = functions.firstOrNull { it.isPreview }
            ?: functions.firstOrNull { it.name == "Main" || it.name == "App" || it.name == "Hello" }
            ?: functions.firstOrNull()
}

class ParseException(message: String) : Exception(message)

private enum class TokenType { IDENT, NUMBER, STRING, SYMBOL, EOF }
private data class Token(val type: TokenType, val text: String, val position: Int)

private fun lex(source: String): List<Token> {
    val out = mutableListOf<Token>()
    var i = 0
    val multi = listOf(
        "...", "===", "!==", "==", "!=", "<=", ">=", "&&", "||",
        "++", "--", "+=", "-=", "*=", "/=", "%=", "->", "..", "?.", "?:", "::"
    )
    while (i < source.length) {
        val c = source[i]
        when {
            c.isWhitespace() -> i++
            source.startsWith("//", i) -> {
                while (i < source.length && source[i] != '\n') i++
            }
            source.startsWith("/*", i) -> {
                val end = source.indexOf("*/", i + 2)
                if (end < 0) throw ParseException("Komentar /* belum ditutup")
                i = end + 2
            }
            source.startsWith("\"\"\"", i) -> {
                val end = source.indexOf("\"\"\"", i + 3)
                if (end < 0) throw ParseException("String triple-quote belum ditutup")
                out += Token(TokenType.STRING, source.substring(i, end + 3), i)
                i = end + 3
            }
            c == '"' -> {
                val start = i
                i++
                while (i < source.length) {
                    if (source[i] == '\\') i += 2
                    else if (source[i] == '"') { i++; break }
                    else if (source[i] == '\n') throw ParseException("String belum ditutup")
                    else i++
                }
                out += Token(TokenType.STRING, source.substring(start, i), start)
            }
            c == '\'' -> {
                val start = i
                i++
                while (i < source.length) {
                    if (source[i] == '\\') i += 2
                    else if (source[i] == '\'') { i++; break }
                    else i++
                }
                out += Token(TokenType.STRING, source.substring(start, i), start)
            }
            c.isDigit() -> {
                val start = i
                if (source.startsWith("0x", i) || source.startsWith("0X", i) ||
                    source.startsWith("0b", i) || source.startsWith("0B", i)
                ) {
                    i += 2
                    while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_')) i++
                } else {
                    while (i < source.length && (source[i].isDigit() || source[i] == '_')) i++
                    if (i < source.length && source[i] == '.' &&
                        i + 1 < source.length && source[i + 1].isDigit()
                    ) {
                        i++
                        while (i < source.length && (source[i].isDigit() || source[i] == '_')) i++
                    }
                    if (i < source.length && (source[i] == 'e' || source[i] == 'E')) {
                        var j = i + 1
                        if (j < source.length && (source[j] == '+' || source[j] == '-')) j++
                        if (j < source.length && source[j].isDigit()) {
                            i = j
                            while (i < source.length && source[i].isDigit()) i++
                        }
                    }
                    if (i < source.length && source[i] in "fFLl") i++
                }
                out += Token(TokenType.NUMBER, source.substring(start, i), start)
            }
            c.isLetter() || c == '_' -> {
                val start = i
                while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_')) i++
                out += Token(TokenType.IDENT, source.substring(start, i), start)
            }
            else -> {
                val symbol = multi.firstOrNull { source.startsWith(it, i) }
                if (symbol != null) {
                    out += Token(TokenType.SYMBOL, symbol, i)
                    i += symbol.length
                } else if (c in "(){}[],.=<>+-*/%!?:;@") {
                    out += Token(TokenType.SYMBOL, c.toString(), i)
                    i++
                } else {
                    throw ParseException("Karakter tidak dikenal: $c")
                }
            }
        }
    }
    out += Token(TokenType.EOF, "", source.length)
    return out
}

private class Parser(private val tokens: List<Token>) {
    private var pos = 0

    private fun peek(offset: Int = 0): Token = tokens[minOf(pos + offset, tokens.lastIndex)]
    private fun next(): Token = tokens[pos].also { if (pos < tokens.lastIndex) pos++ }
    private fun check(text: String): Boolean = peek().text == text
    private fun checkIdent(text: String): Boolean =
        peek().type == TokenType.IDENT && peek().text == text
    private fun match(text: String): Boolean = if (check(text)) { next(); true } else false
    private fun matchIdent(text: String): Boolean =
        if (checkIdent(text)) { next(); true } else false
    private fun expect(text: String): Token {
        if (!check(text)) {
            val near = peek().text.ifEmpty { "akhir kode" }
            throw ParseException("Diharapkan '$text', ketemu '$near'")
        }
        return next()
    }
    private fun expectIdent(): String {
        val token = peek()
        if (token.type != TokenType.IDENT) {
            throw ParseException("Diharapkan nama, ketemu '${token.text.ifEmpty { "akhir kode" }}'")
        }
        return next().text
    }

    fun parseProgram(): Program {
        val functions = mutableListOf<FunctionDef>()
        while (peek().type != TokenType.EOF) {
            val annotations = parseAnnotations()
            skipModifiers()
            when {
                checkIdent("fun") -> functions += parseFunction(annotations)
                peek().type == TokenType.EOF -> Unit
                else -> next()
            }
        }
        if (functions.isEmpty()) {
            throw ParseException("Tidak ada fungsi yang bisa dirender")
        }
        return Program(functions)
    }

    private fun parseAnnotations(): Set<String> {
        val names = mutableSetOf<String>()
        while (match("@")) {
            if (checkIdent("file") || checkIdent("use")) {
                next()
                match(":")
            }
            var name = expectIdent()
            while (match(".")) name = expectIdent()
            names += name
            if (check("(")) skipBalanced("(", ")")
            if (check("[")) skipBalanced("[", "]")
        }
        return names
    }

    private fun skipBalanced(open: String, close: String) {
        expect(open)
        var depth = 1
        while (depth > 0 && peek().type != TokenType.EOF) {
            val text = next().text
            if (text == open) depth++
            if (text == close) depth--
        }
    }

    private fun skipModifiers() {
        val modifiers = setOf(
            "public", "private", "internal", "protected", "open", "final",
            "abstract", "override", "suspend", "inline", "noinline",
            "crossinline", "lateinit", "const", "sealed", "inner",
            "operator", "infix", "external", "tailrec"
        )
        while (peek().type == TokenType.IDENT && peek().text in modifiers) next()
    }

    private fun skipType(stop: Set<String>) {
        var angle = 0
        var paren = 0
        var bracket = 0
        while (peek().type != TokenType.EOF) {
            val text = peek().text
            if (angle == 0 && paren == 0 && bracket == 0 && text in stop) return
            when (text) {
                "<" -> angle++
                ">" -> if (angle > 0) angle--
                "(" -> paren++
                ")" -> if (paren > 0) paren-- else return
                "[" -> bracket++
                "]" -> if (bracket > 0) bracket--
            }
            next()
        }
    }

    private fun parseFunction(annotations: Set<String>): FunctionDef {
        expectIdent() // fun
        if (check("<")) skipType(setOf("("))
        // Extension receiver, for example fun String.Hello()
        var name = expectIdent()
        while (match(".")) name = expectIdent()
        expect("(")
        val params = mutableListOf<Param>()
        while (!check(")") && peek().type != TokenType.EOF) {
            parseAnnotations()
            skipModifiers()
            if (check(")")) break
            if (checkIdent("vararg")) next()
            val paramName = expectIdent()
            if (match(":")) skipType(setOf(",", ")", "="))
            val default = if (match("=")) parseExpr() else null
            params += Param(paramName, default)
            if (!match(",")) break
        }
        expect(")")
        if (match(":")) skipType(setOf("{", "="))
        val body = if (match("=")) {
            listOf<Stmt>(ExprStmt(parseExpr()))
        } else {
            parseBlock()
        }
        return FunctionDef(name, params, body, "Preview" in annotations)
    }

    private fun parseBlock(): List<Stmt> {
        expect("{")
        val statements = mutableListOf<Stmt>()
        while (!check("}") && peek().type != TokenType.EOF) {
            if (match(";")) continue
            statements += parseStatement()
        }
        expect("}")
        return statements
    }

    private fun parseBodyOrStatement(): List<Stmt> =
        if (check("{")) parseBlock() else listOf(parseStatement())

    private fun parseStatement(): Stmt {
        parseAnnotations()
        return when {
            checkIdent("val") || checkIdent("var") -> parseDecl()
            checkIdent("for") -> parseFor()
            checkIdent("while") -> parseWhile()
            checkIdent("return") -> {
                next()
                if (check("}") || check(";")) ReturnStmt(null)
                else ReturnStmt(parseExpr())
            }
            checkIdent("try") -> {
                next()
                val body = parseBlock()
                while (matchIdent("catch")) {
                    if (check("(")) skipBalanced("(", ")")
                    if (check("{")) parseBlock()
                }
                if (matchIdent("finally") && check("{")) parseBlock()
                ExprStmt(IfExpr(Lit(true), body, emptyList()))
            }
            peek().type == TokenType.IDENT &&
                peek(1).text in setOf("=", "+=", "-=", "*=", "/=", "%=", "++", "--") -> {
                val name = next().text
                val op = next().text
                val value = if (op == "++" || op == "--") null else parseExpr()
                AssignStmt(name, op, value)
            }
            else -> ExprStmt(parseExpr())
        }
    }

    private fun parseDecl(): Stmt {
        val mutable = next().text == "var"
        if (check("(")) {
            skipBalanced("(", ")")
            if (match("=")) parseExpr()
            return DeclStmt("_", mutable, Lit(null), false)
        }
        val name = expectIdent()
        if (match(":")) skipType(setOf("=", "by"))
        var init: Expr? = null
        if (matchIdent("by")) {
            init = parseExpr()
        } else if (match("=")) {
            init = parseExpr()
        }
        val isState = init != null && exprContainsName(init, "mutableStateOf")
        return DeclStmt(name, mutable, init, isState)
    }

    private fun parseFor(): Stmt {
        next() // for
        expect("(")
        val item = if (check("(")) {
            skipBalanced("(", ")")
            "item"
        } else {
            expectIdent()
        }
        if (!matchIdent("in")) throw ParseException("Diharapkan 'in' di for loop")
        val iterable = parseExpr()
        expect(")")
        return ForStmt(item, iterable, parseBodyOrStatement())
    }

    private fun parseWhile(): Stmt {
        next() // while
        expect("(")
        val cond = parseExpr()
        expect(")")
        return WhileStmt(cond, parseBodyOrStatement())
    }

    fun parseExpr(): Expr = parseElvis()

    private fun parseElvis(): Expr {
        var left = parseOr()
        if (match("?:")) left = BinaryExpr("?:", left, parseElvis())
        return left
    }

    private fun parseOr(): Expr {
        var left = parseAnd()
        while (match("||")) left = BinaryExpr("||", left, parseAnd())
        return left
    }

    private fun parseAnd(): Expr {
        var left = parseEquality()
        while (match("&&")) left = BinaryExpr("&&", left, parseEquality())
        return left
    }

    private fun parseEquality(): Expr {
        var left = parseComparison()
        while (check("==") || check("!=") || check("===") || check("!==")) {
            val op = next().text
            left = BinaryExpr(op, left, parseComparison())
        }
        return left
    }

    private fun parseComparison(): Expr {
        var left = parseRange()
        while (true) {
            val op = when {
                check("<") || check(">") || check("<=") || check(">=") -> next().text
                checkIdent("in") -> { next(); "in" }
                check("!") && peek(1).type == TokenType.IDENT && peek(1).text == "in" -> {
                    next(); next(); "!in"
                }
                checkIdent("is") -> { next(); skipType(setOf("&&", "||", ")", "{", ",")); "is" }
                else -> return left
            }
            left = if (op == "is") Lit(true) else BinaryExpr(op, left, parseRange())
        }
    }

    private fun parseRange(): Expr {
        var left = parseAdditive()
        while (true) {
            left = when {
                match("..") -> BinaryExpr("..", left, parseAdditive())
                checkIdent("downTo") -> { next(); BinaryExpr("downTo", left, parseAdditive()) }
                checkIdent("until") -> { next(); BinaryExpr("until", left, parseAdditive()) }
                checkIdent("step") -> { next(); BinaryExpr("step", left, parseAdditive()) }
                checkIdent("to") -> { next(); BinaryExpr("to", left, parseAdditive()) }
                else -> return left
            }
        }
    }

    private fun parseAdditive(): Expr {
        var left = parseMultiplicative()
        while (check("+") || check("-")) {
            val op = next().text
            left = BinaryExpr(op, left, parseMultiplicative())
        }
        return left
    }

    private fun parseMultiplicative(): Expr {
        var left = parseUnary()
        while (check("*") || check("/") || check("%")) {
            val op = next().text
            left = BinaryExpr(op, left, parseUnary())
        }
        return left
    }

    private fun parseUnary(): Expr = when {
        match("!") -> UnaryExpr("!", parseUnary())
        match("-") -> UnaryExpr("-", parseUnary())
        match("+") -> parseUnary()
        match("++") -> UnaryExpr("pre++", parseUnary())
        match("--") -> UnaryExpr("pre--", parseUnary())
        else -> parsePostfix()
    }

    private fun parsePostfix(): Expr {
        var expr = parsePrimary()
        while (true) {
            expr = when {
                match(".") || match("?.") -> MemberExpr(expr, expectIdent())
                check("(") && expr !is Lit && expr !is StrLit -> {
                    val args = parseCallArgs()
                    val trailing = if (check("{")) parseLambda() else null
                    CallExpr(expr, args, trailing)
                }
                match("[") -> {
                    val index = parseExpr()
                    expect("]")
                    IndexExpr(expr, index)
                }
                check("{") && (expr is NameExpr || expr is MemberExpr || expr is CallExpr) -> {
                    CallExpr(expr, emptyList(), parseLambda())
                }
                match("++") -> UnaryExpr("post++", expr)
                match("--") -> UnaryExpr("post--", expr)
                checkIdent("as") -> {
                    next()
                    match("?")
                    skipType(setOf("&&", "||", ")", "{", ",", "==", "!=", "->"))
                    expr
                }
                else -> return expr
            }
        }
    }

    private fun trySkipGenerics(): Boolean {
        val saved = pos
        var depth = 0
        while (peek().type != TokenType.EOF) {
            val text = peek().text
            when {
                text == "<" -> depth++
                text == ">" -> {
                    depth--
                    if (depth == 0) {
                        next()
                        if (check("(") || check("{") || check(".")) return true
                        pos = saved
                        return false
                    }
                }
                peek().type == TokenType.IDENT || text in setOf(".", ",", "?", "*") -> Unit
                else -> {
                    pos = saved
                    return false
                }
            }
            next()
        }
        pos = saved
        return false
    }

    private fun parseCallArgs(): List<Arg> {
        expect("(")
        val args = mutableListOf<Arg>()
        while (!check(")") && peek().type != TokenType.EOF) {
            if (match("*")) {
                args += Arg(null, parseExpr())
            } else if (peek().type == TokenType.IDENT && peek(1).text == "=") {
                val name = next().text
                expect("=")
                args += Arg(name, parseExpr())
            } else {
                args += Arg(null, parseExpr())
            }
            if (!match(",")) break
        }
        expect(")")
        return args
    }

    private fun parseLambda(): LambdaExpr {
        expect("{")
        return parseLambdaRest()
    }

    private fun parseLambdaRest(): LambdaExpr {
        val saved = pos
        val params = mutableListOf<String>()
        var looksLikeParams = false
        if (peek().type == TokenType.IDENT &&
            peek(1).text in setOf(",", ":", "->")
        ) {
            looksLikeParams = true
            while (true) {
                if (peek().type != TokenType.IDENT) { looksLikeParams = false; break }
                params += next().text
                if (match(":")) skipType(setOf(",", "->"))
                if (match(",")) continue
                if (match("->")) break
                looksLikeParams = false
                break
            }
        }
        if (!looksLikeParams) {
            pos = saved
            params.clear()
        }
        val body = mutableListOf<Stmt>()
        while (!check("}") && peek().type != TokenType.EOF) {
            if (match(";")) continue
            body += parseStatement()
        }
        expect("}")
        return LambdaExpr(params, body)
    }

    private fun parsePrimary(): Expr {
        val token = next()
        return when (token.type) {
            TokenType.NUMBER -> Lit(parseNumber(token.text))
            TokenType.STRING -> when {
                token.text.startsWith("\"\"\"") ->
                    StrLit(token.text.removePrefix("\"\"\"").removeSuffix("\"\"\""))
                token.text.startsWith("'") ->
                    Lit(token.text.trim('\'').replace("\\n", "\n").replace("\\'", "'"))
                else -> StrLit(token.text.removePrefix("\"").removeSuffix("\""))
            }
            TokenType.IDENT -> when (token.text) {
                "true" -> Lit(true)
                "false" -> Lit(false)
                "null" -> Lit(null)
                "if" -> parseIfRest()
                "when" -> parseWhenRest()
                else -> NameExpr(token.text)
            }
            TokenType.SYMBOL -> when (token.text) {
                "(" -> {
                    val expr = parseExpr()
                    expect(")")
                    expr
                }
                "{" -> parseLambdaRest()
                else -> throw ParseException("Tidak terduga '${token.text}'")
            }
            TokenType.EOF -> throw ParseException("Kode berakhir tiba-tiba")
        }
    }

    private fun parseIfRest(): Expr {
        expect("(")
        val cond = parseExpr()
        expect(")")
        val thenBody = parseBodyOrStatement()
        val elseBody = if (matchIdent("else")) {
            if (checkIdent("if")) listOf<Stmt>(ExprStmt(parseExpr()))
            else parseBodyOrStatement()
        } else {
            emptyList()
        }
        return IfExpr(cond, thenBody, elseBody)
    }

    private fun parseWhenRest(): Expr {
        val subject = if (check("(")) {
            next()
            val expr = parseExpr()
            expect(")")
            expr
        } else {
            null
        }
        expect("{")
        val branches = mutableListOf<WhenBranch>()
        while (!check("}") && peek().type != TokenType.EOF) {
            if (match(";")) continue
            val conditions = if (matchIdent("else")) {
                null
            } else {
                val list = mutableListOf<Expr>()
                list += parseExpr()
                while (match(",")) list += parseExpr()
                list
            }
            expect("->")
            branches += WhenBranch(conditions, parseBodyOrStatement())
        }
        expect("}")
        return WhenExpr(subject, branches)
    }
}

private fun parseNumber(raw: String): Any {
    val text = raw.replace("_", "")
    return when {
        text.startsWith("0x", true) -> {
            val value = text.drop(2).removeSuffix("L").removeSuffix("l")
                .toLongOrNull(16) ?: 0L
            if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) value.toInt() else value
        }
        text.startsWith("0b", true) -> {
            val value = text.drop(2).removeSuffix("L").removeSuffix("l")
                .toLongOrNull(2) ?: 0L
            if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) value.toInt() else value
        }
        text.endsWith("f", true) -> text.dropLast(1).toFloatOrNull() ?: 0f
        text.endsWith("L", true) -> text.dropLast(1).toLongOrNull() ?: 0L
        text.contains('.') || text.contains('e', true) -> text.toDoubleOrNull() ?: 0.0
        else -> text.toIntOrNull() ?: text.toLongOrNull() ?: 0
    }
}

fun exprContainsName(expr: Expr, name: String): Boolean = when (expr) {
    is NameExpr -> expr.id == name
    is MemberExpr -> expr.name == name || exprContainsName(expr.target, name)
    is CallExpr -> exprContainsName(expr.target, name) ||
        expr.args.any { exprContainsName(it.value, name) } ||
        (expr.trailing?.body?.any { stmtContainsName(it, name) } ?: false)
    is BinaryExpr -> exprContainsName(expr.left, name) || exprContainsName(expr.right, name)
    is UnaryExpr -> exprContainsName(expr.expr, name)
    is IndexExpr -> exprContainsName(expr.target, name) || exprContainsName(expr.index, name)
    is LambdaExpr -> expr.body.any { stmtContainsName(it, name) }
    is IfExpr -> exprContainsName(expr.cond, name)
    is WhenExpr -> expr.subject?.let { exprContainsName(it, name) } ?: false
    else -> false
}

private fun stmtContainsName(stmt: Stmt, name: String): Boolean = when (stmt) {
    is DeclStmt -> stmt.init?.let { exprContainsName(it, name) } ?: false
    is AssignStmt -> stmt.value?.let { exprContainsName(it, name) } ?: false
    is ExprStmt -> exprContainsName(stmt.expr, name)
    is ForStmt -> exprContainsName(stmt.iterable, name) ||
        stmt.body.any { stmtContainsName(it, name) }
    is WhileStmt -> exprContainsName(stmt.cond, name) ||
        stmt.body.any { stmtContainsName(it, name) }
    is ReturnStmt -> stmt.expr?.let { exprContainsName(it, name) } ?: false
}

fun parseSource(source: String): Program {
    val withoutImports = source.lineSequence()
        .filter { line ->
            val trimmed = line.trimStart()
            !trimmed.startsWith("package ") && !trimmed.startsWith("import ")
        }
        .joinToString("\n")
    val hasFunction = Regex("""\bfun\s+[A-Za-z_][A-Za-z0-9_]*\s*\(""")
        .containsMatchIn(withoutImports)
    val code = if (hasFunction) {
        withoutImports
    } else {
        "@Preview\n@Composable\nfun Main() {\n$withoutImports\n}"
    }
    return Parser(lex(code)).parseProgram()
}

fun parseTemplateExpression(source: String): Expr =
    Parser(lex(source)).parseExpr()
