package id.compose.cepat

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

class Runtime {
    val states = mutableMapOf<String, MutableState<Any?>>()
    val scrollStates = mutableMapOf<String, ScrollState>()
    var themeColors: Map<String, Any?> = emptyMap()
    var textStyles: Map<String, Any?> = emptyMap()
    var depth = 0
}

class Env(
    val runtime: Runtime,
    val locals: MutableMap<String, Any?> = mutableMapOf(),
    val parent: Env? = null
) {
    fun child(values: Map<String, Any?> = emptyMap()): Env {
        val env = Env(runtime, mutableMapOf(), this)
        env.locals.putAll(values)
        return env
    }

    fun find(name: String): Pair<Boolean, Any?> {
        if (locals.containsKey(name)) return true to locals[name]
        val fromParent = parent?.find(name)
        if (fromParent != null && fromParent.first) return fromParent
        val state = runtime.states[name]
        if (state != null) return true to state.value
        return false to null
    }

    fun assign(name: String, value: Any?) {
        val state = runtime.states[name]
        if (state != null && !locals.containsKey(name)) {
            state.value = value
            return
        }
        if (locals.containsKey(name)) {
            locals[name] = value
            return
        }
        if (parent != null && parent.find(name).first) {
            parent.assign(name, value)
            return
        }
        locals[name] = value
    }
}

data class LambdaValue(val params: List<String>, val body: List<Stmt>, val env: Env)
data class NamedObject(val path: String)
class ReturnException(val value: Any?) : Exception()

fun truthy(value: Any?): Boolean = value == true
fun doubleValue(value: Any?): Double = when (value) {
    is Number -> value.toDouble()
    is Boolean -> if (value) 1.0 else 0.0
    is Dp -> value.value.toDouble()
    is TextUnit -> value.value.toDouble()
    is String -> value.toDoubleOrNull() ?: 0.0
    else -> 0.0
}
fun floatValue(value: Any?): Float = doubleValue(value).toFloat()
fun intValue(value: Any?): Int = doubleValue(value).toInt()
fun dpValue(value: Any?, default: Dp = 0.dp): Dp = when (value) {
    is Dp -> value
    is Number -> value.toFloat().dp
    else -> default
}
fun formatValue(value: Any?): String = when (value) {
    null -> ""
    is Float -> if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString()
    is Double -> if (value == value.toInt().toDouble()) value.toInt().toString() else value.toString()
    else -> value.toString()
}

fun memberPath(expr: Expr): String? = when (expr) {
    is NameExpr -> expr.id
    is MemberExpr -> memberPath(expr.target)?.let { "$it.${expr.name}" }
    else -> null
}

fun CallExpr.argExpr(name: String, index: Int): Expr? =
    args.firstOrNull { it.name == name }?.value
        ?: args.filter { it.name == null }.getOrNull(index)?.value

fun CallExpr.evalArg(name: String, index: Int, env: Env, program: Program): Any? =
    argExpr(name, index)?.let { eval(it, env, program) }

fun CallExpr.contentLambda(name: String = "content"): LambdaExpr? =
    trailing ?: (argExpr(name, Int.MAX_VALUE) as? LambdaExpr)

fun eval(expr: Expr, env: Env, program: Program): Any? = when (expr) {
    is Lit -> expr.value
    is StrLit -> evalTemplate(expr.raw, env, program)
    is NameExpr -> {
        val found = env.find(expr.id)
        when {
            found.first -> found.second
            expr.id == "CircleShape" -> CircleShape
            expr.id == "RectangleShape" -> RectangleShape
            else -> NamedObject(expr.id)
        }
    }
    is MemberExpr -> evalMember(expr, env, program)
    is CallExpr -> evalCall(expr, env, program)
    is BinaryExpr -> evalBinary(expr, env, program)
    is UnaryExpr -> evalUnary(expr, env, program)
    is IndexExpr -> {
        val target = eval(expr.target, env, program)
        val index = eval(expr.index, env, program)
        when (target) {
            is List<*> -> target.getOrNull(intValue(index))
            is Map<*, *> -> target[index]
            is String -> target.getOrNull(intValue(index))?.toString()
            else -> null
        }
    }
    is LambdaExpr -> LambdaValue(expr.params, expr.body, env)
    is IfExpr -> {
        val body = if (truthy(eval(expr.cond, env, program))) expr.thenBody else expr.elseBody
        execStatements(body, env, program)
    }
    is WhenExpr -> {
        val subject = expr.subject?.let { eval(it, env, program) }
        val branch = expr.branches.firstOrNull { candidate ->
            candidate.conditions == null || candidate.conditions.any { condition ->
                if (expr.subject == null) truthy(eval(condition, env, program))
                else valuesEqual(subject, eval(condition, env, program))
            }
        }
        branch?.let { execStatements(it.body, env, program) }
    }
}

private fun evalMember(expr: MemberExpr, env: Env, program: Program): Any? {
    val path = memberPath(expr)
    if (path != null) {
        when {
            path.startsWith("Color.") -> return when (expr.name) {
                "Red" -> Color.Red
                "Green" -> Color.Green
                "Blue" -> Color.Blue
                "Yellow" -> Color.Yellow
                "Cyan" -> Color.Cyan
                "Magenta" -> Color.Magenta
                "White" -> Color.White
                "Black" -> Color.Black
                "Gray" -> Color.Gray
                "DarkGray" -> Color.DarkGray
                "LightGray" -> Color.LightGray
                "Transparent" -> Color.Transparent
                "Unspecified" -> Color.Unspecified
                else -> NamedObject(path)
            }
            path.startsWith("FontWeight.") -> return when (expr.name) {
                "Thin" -> FontWeight.Thin
                "ExtraLight" -> FontWeight.ExtraLight
                "Light" -> FontWeight.Light
                "Normal" -> FontWeight.Normal
                "Medium" -> FontWeight.Medium
                "SemiBold" -> FontWeight.SemiBold
                "Bold" -> FontWeight.Bold
                "ExtraBold" -> FontWeight.ExtraBold
                "Black" -> FontWeight.Black
                else -> FontWeight.Normal
            }
            path.startsWith("FontStyle.") ->
                return if (expr.name == "Italic") FontStyle.Italic else FontStyle.Normal
            path.startsWith("TextAlign.") -> return when (expr.name) {
                "Center" -> TextAlign.Center
                "End" -> TextAlign.End
                "Right" -> TextAlign.Right
                "Justify" -> TextAlign.Justify
                else -> TextAlign.Start
            }
            path == "Alignment.Center" -> return Alignment.Center
            path == "Alignment.CenterHorizontally" -> return Alignment.CenterHorizontally
            path == "Alignment.CenterVertically" -> return Alignment.CenterVertically
            path == "Alignment.Start" -> return Alignment.Start
            path == "Alignment.End" -> return Alignment.End
            path == "Alignment.Top" -> return Alignment.Top
            path == "Alignment.Bottom" -> return Alignment.Bottom
            path == "Alignment.TopStart" -> return Alignment.TopStart
            path == "Alignment.TopCenter" -> return Alignment.TopCenter
            path == "Alignment.TopEnd" -> return Alignment.TopEnd
            path == "Alignment.CenterStart" -> return Alignment.CenterStart
            path == "Alignment.CenterEnd" -> return Alignment.CenterEnd
            path == "Alignment.BottomStart" -> return Alignment.BottomStart
            path == "Alignment.BottomCenter" -> return Alignment.BottomCenter
            path == "Alignment.BottomEnd" -> return Alignment.BottomEnd
            path.startsWith("Arrangement.") -> return when (expr.name) {
                "Center" -> androidx.compose.foundation.layout.Arrangement.Center
                "Top" -> androidx.compose.foundation.layout.Arrangement.Top
                "Bottom" -> androidx.compose.foundation.layout.Arrangement.Bottom
                "Start" -> androidx.compose.foundation.layout.Arrangement.Start
                "End" -> androidx.compose.foundation.layout.Arrangement.End
                "SpaceBetween" -> androidx.compose.foundation.layout.Arrangement.SpaceBetween
                "SpaceAround" -> androidx.compose.foundation.layout.Arrangement.SpaceAround
                "SpaceEvenly" -> androidx.compose.foundation.layout.Arrangement.SpaceEvenly
                else -> NamedObject(path)
            }
            path.startsWith("MaterialTheme.colorScheme.") ->
                return env.runtime.themeColors[expr.name] ?: NamedObject(path)
            path.startsWith("MaterialTheme.typography.") ->
                return env.runtime.textStyles[expr.name] ?: NamedObject(path)
            path == "Dp.Unspecified" -> return Dp.Unspecified
            path == "Dp.Infinity" -> return Dp.Infinity
            path == "TextUnit.Unspecified" -> return TextUnit.Unspecified
        }
    }
    val target = eval(expr.target, env, program)
    return when {
        target is Number && expr.name == "dp" -> target.toFloat().dp
        target is Number && expr.name == "sp" -> target.toFloat().sp
        target is String && expr.name == "length" -> target.length
        target is List<*> && expr.name == "size" -> target.size
        target is List<*> && expr.name == "indices" -> target.indices
        target is Map<*, *> && expr.name == "size" -> target.size
        target is Map<*, *> && expr.name == "keys" -> target.keys.toList()
        target is Map<*, *> && expr.name == "values" -> target.values.toList()
        target is Pair<*, *> && expr.name == "first" -> target.first
        target is Pair<*, *> && expr.name == "second" -> target.second
        target is Dp && expr.name == "value" -> target.value
        target is Color && expr.name == "alpha" -> target.alpha
        expr.name == "value" -> target
        target is NamedObject -> NamedObject("${target.path}.${expr.name}")
        else -> null
    }
}

private fun evalCall(expr: CallExpr, env: Env, program: Program): Any? {
    val targetPath = memberPath(expr.target)
    if (targetPath == "Modifier" || targetPath?.startsWith("Modifier.") == true) {
        return evalModifier(expr, env, program)
    }
    val name = when (val target = expr.target) {
        is NameExpr -> target.id
        is MemberExpr -> target.name
        else -> null
    }
    val positional = expr.args.filter { it.name == null }
    fun arg(index: Int): Any? = positional.getOrNull(index)?.let { eval(it.value, env, program) }
    fun namedArg(argName: String, index: Int): Any? = expr.evalArg(argName, index, env, program)

    when (name) {
        "listOf", "mutableListOf", "arrayListOf" ->
            return expr.args.map { eval(it.value, env, program) }
        "setOf", "mutableSetOf" ->
            return expr.args.map { eval(it.value, env, program) }.distinct()
        "mapOf", "mutableMapOf" -> {
            val map = mutableMapOf<Any?, Any?>()
            expr.args.forEach {
                val pair = eval(it.value, env, program) as? Pair<*, *>
                if (pair != null) map[pair.first] = pair.second
            }
            return map
        }
        "remember", "rememberSaveable", "derivedStateOf" -> {
            val lambda = expr.trailing
                ?: (positional.firstOrNull()?.value as? LambdaExpr)
            return lambda?.let { execLambda(LambdaValue(it.params, it.body, env), emptyList(), program) }
                ?: arg(0)
        }
        "mutableStateOf", "mutableIntStateOf", "mutableFloatStateOf", "mutableLongStateOf" ->
            return arg(0)
        "rememberScrollState" ->
            return env.runtime.scrollStates.getOrPut(expr.toString()) { ScrollState(0) }
        "RoundedCornerShape" -> {
            val percent = namedArg("percent", -1)
            if (percent is Number) return RoundedCornerShape(percent.toInt())
            val values = expr.args.map { dpValue(eval(it.value, env, program)) }
            return when (values.size) {
                0 -> RoundedCornerShape(0.dp)
                1 -> RoundedCornerShape(values[0])
                2 -> RoundedCornerShape(values[0], values[1], values[0], values[1])
                else -> RoundedCornerShape(
                    values.getOrElse(0) { 0.dp }, values.getOrElse(1) { 0.dp },
                    values.getOrElse(2) { 0.dp }, values.getOrElse(3) { 0.dp }
                )
            }
        }
        "CutCornerShape" -> {
            val value = dpValue(arg(0))
            return CutCornerShape(value)
        }
        "Color" -> {
            val values = expr.args.map { eval(it.value, env, program) }
            return when {
                values.size == 1 && values[0] is Number ->
                    Color((values[0] as Number).toLong())
                values.size >= 3 && values.all { it is Float || it is Double } -> Color(
                    floatValue(values[0]), floatValue(values[1]), floatValue(values[2]),
                    if (values.size > 3) floatValue(values[3]) else 1f
                )
                values.size >= 3 -> Color(
                    intValue(values[0]), intValue(values[1]), intValue(values[2]),
                    if (values.size > 3) intValue(values[3]) else 255
                )
                else -> Color.Unspecified
            }
        }
        "Dp" -> return dpValue(arg(0))
        "PaddingValues" -> {
            val all = namedArg("all", -1)
            if (all != null) return PaddingValues(dpValue(all))
            val horizontal = namedArg("horizontal", -1)
            val vertical = namedArg("vertical", -1)
            if (horizontal != null || vertical != null) {
                return PaddingValues(
                    horizontal = dpValue(horizontal), vertical = dpValue(vertical)
                )
            }
            val values = expr.args.map { dpValue(eval(it.value, env, program)) }
            return when (values.size) {
                0 -> PaddingValues(0.dp)
                1 -> PaddingValues(values[0])
                else -> PaddingValues(
                    start = dpValue(namedArg("start", 0)),
                    top = dpValue(namedArg("top", 1)),
                    end = dpValue(namedArg("end", 2)),
                    bottom = dpValue(namedArg("bottom", 3))
                )
            }
        }
        "darkColorScheme" -> return NamedObject("darkColorScheme")
        "lightColorScheme" -> return NamedObject("lightColorScheme")
        "maxOf" -> return expr.args.map { doubleValue(eval(it.value, env, program)) }.maxOrNull()
        "minOf" -> return expr.args.map { doubleValue(eval(it.value, env, program)) }.minOrNull()
        "abs" -> return kotlin.math.abs(doubleValue(arg(0)))
        "sqrt" -> return kotlin.math.sqrt(doubleValue(arg(0)))
        "round" -> return kotlin.math.round(doubleValue(arg(0)))
        "floor" -> return kotlin.math.floor(doubleValue(arg(0)))
        "ceil" -> return kotlin.math.ceil(doubleValue(arg(0)))
        "delay", "println", "print", "require", "check" -> return null
    }

    if (targetPath?.startsWith("Arrangement.") == true && name == "spacedBy") {
        return androidx.compose.foundation.layout.Arrangement.spacedBy(
            dpValue(arg(0))
        )
    }

    if (targetPath?.startsWith("Brush.") == true) {
        val colors = (namedArg("colors", 0) as? List<*>)
            ?.filterIsInstance<Color>()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(Color.Transparent, Color.Transparent)
        return when (name) {
            "horizontalGradient" -> Brush.horizontalGradient(colors)
            "radialGradient" -> Brush.radialGradient(colors)
            "sweepGradient" -> Brush.sweepGradient(colors)
            else -> Brush.verticalGradient(colors)
        }
    }

    if (expr.target is MemberExpr) {
        val receiver = eval(expr.target.target, env, program)
        val lambda = expr.trailing?.let { LambdaValue(it.params, it.body, env) }
            ?: (positional.firstOrNull()?.value as? LambdaExpr)
                ?.let { LambdaValue(it.params, it.body, env) }
        when (name) {
            "toString" -> return formatValue(receiver)
            "toInt" -> return intValue(receiver)
            "toFloat" -> return floatValue(receiver)
            "toDouble" -> return doubleValue(receiver)
            "toLong" -> return doubleValue(receiver).toLong()
            "uppercase" -> return formatValue(receiver).uppercase()
            "lowercase" -> return formatValue(receiver).lowercase()
            "trim" -> return formatValue(receiver).trim()
            "isEmpty" -> return (receiver as? String)?.isEmpty()
                ?: (receiver as? List<*>)?.isEmpty() ?: false
            "isNotEmpty" -> return (receiver as? String)?.isNotEmpty()
                ?: (receiver as? List<*>)?.isNotEmpty() ?: false
            "isBlank" -> return formatValue(receiver).isBlank()
            "isNotBlank" -> return formatValue(receiver).isNotBlank()
            "contains" -> return when (receiver) {
                is String -> receiver.contains(formatValue(arg(0)))
                is List<*> -> receiver.contains(arg(0))
                else -> false
            }
            "startsWith" -> return formatValue(receiver).startsWith(formatValue(arg(0)))
            "endsWith" -> return formatValue(receiver).endsWith(formatValue(arg(0)))
            "replace" -> return formatValue(receiver)
                .replace(formatValue(arg(0)), formatValue(arg(1)))
            "split" -> return formatValue(receiver).split(formatValue(arg(0)))
            "substring" -> {
                val text = formatValue(receiver)
                val start = intValue(arg(0)).coerceIn(0, text.length)
                val end = if (positional.size > 1) {
                    intValue(arg(1)).coerceIn(start, text.length)
                } else text.length
                return text.substring(start, end)
            }
            "take" -> return when (receiver) {
                is String -> receiver.take(intValue(arg(0)))
                is List<*> -> receiver.take(intValue(arg(0)))
                else -> receiver
            }
            "drop" -> return when (receiver) {
                is String -> receiver.drop(intValue(arg(0)))
                is List<*> -> receiver.drop(intValue(arg(0)))
                else -> receiver
            }
            "first" -> return (receiver as? List<*>)?.firstOrNull()
            "last" -> return (receiver as? List<*>)?.lastOrNull()
            "firstOrNull" -> return (receiver as? List<*>)?.firstOrNull()
            "lastOrNull" -> return (receiver as? List<*>)?.lastOrNull()
            "indexOf" -> return (receiver as? List<*>)?.indexOf(arg(0)) ?: -1
            "reversed" -> return (receiver as? List<*>)?.reversed()
            "sorted" -> return (receiver as? List<*>)
                ?.sortedBy { doubleValue(it) }
            "sum" -> return (receiver as? List<*>)
                ?.sumOf { doubleValue(it) } ?: 0.0
            "count" -> return (receiver as? List<*>)?.size ?: 0
            "joinToString" -> return (receiver as? List<*>)
                ?.joinToString(formatValue(arg(0)).ifEmpty { ", " }) { formatValue(it) }
                ?: ""
            "map" -> return if (receiver is List<*> && lambda != null) {
                receiver.map { execLambda(lambda, listOf(it), program) }
            } else emptyList<Any?>()
            "filter" -> return if (receiver is List<*> && lambda != null) {
                receiver.filter { truthy(execLambda(lambda, listOf(it), program)) }
            } else emptyList<Any?>()
            "forEach", "forEachIndexed" -> {
                if (receiver is List<*> && lambda != null) {
                    receiver.forEachIndexed { index, item ->
                        if (name == "forEachIndexed") {
                            execLambda(lambda, listOf(index, item), program)
                        } else {
                            execLambda(lambda, listOf(item), program)
                        }
                    }
                }
                return null
            }
            "any" -> return if (receiver is List<*> && lambda != null) {
                receiver.any { truthy(execLambda(lambda, listOf(it), program)) }
            } else false
            "all" -> return if (receiver is List<*> && lambda != null) {
                receiver.all { truthy(execLambda(lambda, listOf(it), program)) }
            } else false
            "none" -> return if (receiver is List<*> && lambda != null) {
                receiver.none { truthy(execLambda(lambda, listOf(it), program)) }
            } else true
            "find" -> return if (receiver is List<*> && lambda != null) {
                receiver.firstOrNull { truthy(execLambda(lambda, listOf(it), program)) }
            } else null
            "let", "run" -> return lambda?.let { execLambda(it, listOf(receiver), program) }
            "also", "apply" -> {
                lambda?.let { execLambda(it, listOf(receiver), program) }
                return receiver
            }
            "copy" -> {
                if (receiver is Color) {
                    val alpha = namedArg("alpha", -1)
                    return if (alpha is Number) receiver.copy(alpha = alpha.toFloat())
                    else receiver
                }
            }
            "format" -> return formatValue(arg(0))
        }
        if (receiver is NamedObject) return NamedObject("${receiver.path}.${name}()")
    }

    if (name != null && program.byName.containsKey(name)) {
        val function = program.byName.getValue(name)
        val child = env.child()
        function.params.forEachIndexed { index, param ->
            val value = expr.evalArg(param.name, index, env, program)
                ?: param.default?.let { eval(it, env, program) }
            child.locals[param.name] = value
        }
        return try {
            execStatements(function.body, child, program)
        } catch (e: ReturnException) {
            e.value
        }
    }

    val targetValue = eval(expr.target, env, program)
    if (targetValue is LambdaValue) {
        val values = expr.args.map { eval(it.value, env, program) }
        return execLambda(targetValue, values, program)
    }
    return null
}

fun valuesEqual(left: Any?, right: Any?): Boolean =
    if (left is Number && right is Number) left.toDouble() == right.toDouble()
    else left == right

private fun evalBinary(expr: BinaryExpr, env: Env, program: Program): Any? {
    when (expr.op) {
        "&&" -> return truthy(eval(expr.left, env, program)) &&
            truthy(eval(expr.right, env, program))
        "||" -> return truthy(eval(expr.left, env, program)) ||
            truthy(eval(expr.right, env, program))
        "?:" -> return eval(expr.left, env, program) ?: eval(expr.right, env, program)
        "to" -> return eval(expr.left, env, program) to eval(expr.right, env, program)
    }
    val left = eval(expr.left, env, program)
    val right = eval(expr.right, env, program)
    return when (expr.op) {
        ".." -> if (left is Float || left is Double || right is Float || right is Double) {
            floatValue(left)..floatValue(right)
        } else {
            intValue(left)..intValue(right)
        }
        "downTo" -> intValue(left) downTo intValue(right)
        "until" -> intValue(left) until intValue(right)
        "step" -> when (left) {
            is IntProgression -> left step intValue(right).coerceAtLeast(1)
            is IntRange -> left step intValue(right).coerceAtLeast(1)
            else -> left
        }
        "==", "===" -> valuesEqual(left, right)
        "!=", "!==" -> !valuesEqual(left, right)
        "<" -> compareValues(left, right) < 0
        ">" -> compareValues(left, right) > 0
        "<=" -> compareValues(left, right) <= 0
        ">=" -> compareValues(left, right) >= 0
        "in" -> containsValue(right, left)
        "!in" -> !containsValue(right, left)
        "+" -> when {
            left is String || right is String -> formatValue(left) + formatValue(right)
            left is Dp && right is Dp -> left + right
            left is List<*> -> left + listOf(right)
            else -> numericResult(left, right, doubleValue(left) + doubleValue(right))
        }
        "-" -> if (left is Dp && right is Dp) left - right
        else numericResult(left, right, doubleValue(left) - doubleValue(right))
        "*" -> when {
            left is Dp && right is Number -> left * right.toFloat()
            right is Dp && left is Number -> right * left.toFloat()
            else -> numericResult(left, right, doubleValue(left) * doubleValue(right))
        }
        "/" -> when {
            left is Dp && right is Number -> left / right.toFloat()
            (left is Int || left is Long) && (right is Int || right is Long) ->
                if (intValue(right) == 0) 0 else intValue(left) / intValue(right)
            else -> numericResult(left, right, doubleValue(left) / doubleValue(right))
        }
        "%" -> if ((left is Int || left is Long) && (right is Int || right is Long)) {
            if (intValue(right) == 0) 0 else intValue(left) % intValue(right)
        } else {
            numericResult(left, right, doubleValue(left) % doubleValue(right))
        }
        else -> null
    }
}

private fun numericResult(left: Any?, right: Any?, result: Double): Any = when {
    left is Float || right is Float -> result.toFloat()
    left is Double || right is Double -> result
    left is Long || right is Long -> result.toLong()
    else -> result.toInt()
}

private fun compareValues(left: Any?, right: Any?): Int =
    if (left is String && right is String) left.compareTo(right)
    else doubleValue(left).compareTo(doubleValue(right))

private fun containsValue(container: Any?, value: Any?): Boolean = when (container) {
    is List<*> -> container.any { valuesEqual(it, value) }
    is String -> container.contains(formatValue(value))
    is IntRange -> intValue(value) in container
    is IntProgression -> intValue(value) in container
    else -> false
}

private fun evalUnary(expr: UnaryExpr, env: Env, program: Program): Any? {
    return when (expr.op) {
        "!" -> !truthy(eval(expr.expr, env, program))
        "-" -> {
            val value = eval(expr.expr, env, program)
            if (value is Dp) -value else numericResult(value, value, -doubleValue(value))
        }
        "post++", "post--", "pre++", "pre--" -> {
            val name = (expr.expr as? NameExpr)?.id ?: return null
            val old = env.find(name).second
            val delta = if (expr.op.endsWith("++")) 1.0 else -1.0
            val updated = numericResult(old, old, doubleValue(old) + delta)
            env.assign(name, updated)
            if (expr.op.startsWith("pre")) updated else old
        }
        else -> eval(expr.expr, env, program)
    }
}

fun execLambda(lambda: LambdaValue, values: List<Any?>, program: Program): Any? {
    val child = lambda.env.child()
    if (lambda.params.isEmpty()) {
        child.locals["it"] = values.firstOrNull()
    } else {
        lambda.params.forEachIndexed { index, param ->
            child.locals[param] = values.getOrNull(index)
        }
        child.locals["it"] = values.firstOrNull()
    }
    return execStatements(lambda.body, child, program)
}

fun execStatements(statements: List<Stmt>, env: Env, program: Program): Any? {
    var last: Any? = null
    for (statement in statements) {
        last = execStatement(statement, env, program)
    }
    return last
}

fun execStatement(statement: Stmt, env: Env, program: Program): Any? = when (statement) {
    is DeclStmt -> {
        if (statement.isState) {
            if (!env.runtime.states.containsKey(statement.name)) {
                val initial = statement.init?.let { eval(it, env, program) }
                env.runtime.states[statement.name] = mutableStateOf(initial)
            }
            env.runtime.states[statement.name]?.value
        } else {
            val value = statement.init?.let { eval(it, env, program) }
            env.locals[statement.name] = value
            value
        }
    }
    is AssignStmt -> {
        val current = env.find(statement.name).second
        val value = when (statement.op) {
            "++" -> numericResult(current, current, doubleValue(current) + 1)
            "--" -> numericResult(current, current, doubleValue(current) - 1)
            "+=" -> evalBinary(
                BinaryExpr("+", Lit(current), statement.value ?: Lit(0)), env, program
            )
            "-=" -> numericResult(
                current, current,
                doubleValue(current) - doubleValue(statement.value?.let { eval(it, env, program) })
            )
            "*=" -> numericResult(
                current, current,
                doubleValue(current) * doubleValue(statement.value?.let { eval(it, env, program) })
            )
            "/=" -> numericResult(
                current, current,
                doubleValue(current) / doubleValue(statement.value?.let { eval(it, env, program) })
            )
            "%=" -> numericResult(
                current, current,
                doubleValue(current) % doubleValue(statement.value?.let { eval(it, env, program) })
            )
            else -> statement.value?.let { eval(it, env, program) }
        }
        env.assign(statement.name, value)
        value
    }
    is ExprStmt -> eval(statement.expr, env, program)
    is ForStmt -> {
        val values = iterableValues(eval(statement.iterable, env, program))
        var result: Any? = null
        for (value in values.take(1000)) {
            val child = env.child(mapOf(statement.item to value, "it" to value))
            result = execStatements(statement.body, child, program)
        }
        result
    }
    is WhileStmt -> {
        var count = 0
        var result: Any? = null
        while (truthy(eval(statement.cond, env, program)) && count < 1000) {
            result = execStatements(statement.body, env, program)
            count++
        }
        result
    }
    is ReturnStmt -> throw ReturnException(statement.expr?.let { eval(it, env, program) })
}

fun iterableValues(value: Any?): List<Any?> = when (value) {
    is List<*> -> value
    is Set<*> -> value.toList()
    is Map<*, *> -> value.entries.map { it.key to it.value }
    is IntRange -> value.toList()
    is IntProgression -> value.toList()
    is LongRange -> value.toList()
    is String -> value.map { it.toString() }
    is ClosedFloatingPointRange<*> -> listOf(value.start, value.endInclusive)
    null -> emptyList()
    else -> listOf(value)
}

private fun evalTemplate(raw: String, env: Env, program: Program): String {
    val out = StringBuilder()
    var i = 0
    while (i < raw.length) {
        val c = raw[i]
        when {
            c == '\\' && i + 1 < raw.length -> {
                when (val escaped = raw[i + 1]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    'r' -> out.append('\r')
                    'u' -> {
                        val hex = raw.substring(i + 2, minOf(i + 6, raw.length))
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 4
                        } else out.append('u')
                    }
                    else -> out.append(escaped)
                }
                i += 2
            }
            c == '$' && i + 1 < raw.length && raw[i + 1] == '{' -> {
                var depth = 1
                var j = i + 2
                var inString = false
                while (j < raw.length && depth > 0) {
                    val ch = raw[j]
                    if (ch == '"' && (j == 0 || raw[j - 1] != '\\')) inString = !inString
                    if (!inString) {
                        if (ch == '{') depth++
                        if (ch == '}') depth--
                    }
                    j++
                }
                val inner = raw.substring(i + 2, maxOf(i + 2, j - 1))
                val value = runCatching {
                    eval(parseTemplateExpression(inner), env, program)
                }.getOrNull()
                out.append(formatValue(value))
                i = j
            }
            c == '$' && i + 1 < raw.length &&
                (raw[i + 1].isLetter() || raw[i + 1] == '_') -> {
                var j = i + 1
                while (j < raw.length && (raw[j].isLetterOrDigit() || raw[j] == '_')) j++
                val name = raw.substring(i + 1, j)
                out.append(formatValue(env.find(name).second))
                i = j
            }
            else -> {
                out.append(c)
                i++
            }
        }
    }
    return out.toString()
}

fun evalModifier(expr: Expr, env: Env, program: Program): Modifier = when (expr) {
    is NameExpr -> Modifier
    is MemberExpr -> evalModifier(expr.target, env, program)
    is CallExpr -> {
        val target = expr.target
        if (target is MemberExpr) {
            val base = evalModifier(target.target, env, program)
            applyModifier(base, target.name, expr, env, program)
        } else {
            Modifier
        }
    }
    else -> Modifier
}

private fun applyModifier(
    base: Modifier,
    method: String,
    call: CallExpr,
    env: Env,
    program: Program
): Modifier {
    fun value(name: String, index: Int): Any? = call.evalArg(name, index, env, program)
    fun dp(name: String, index: Int): Dp = dpValue(value(name, index))
    val lambda = call.trailing?.let { LambdaValue(it.params, it.body, env) }
        ?: (call.argExpr("onClick", 0) as? LambdaExpr)
            ?.let { LambdaValue(it.params, it.body, env) }
        ?: (call.args.firstOrNull { it.value is LambdaExpr }?.value as? LambdaExpr)
            ?.let { LambdaValue(it.params, it.body, env) }

    return when (method) {
        "padding" -> {
            val first = value("all", 0)
            when {
                first is PaddingValues -> base.padding(first)
                call.argExpr("horizontal", -1) != null ||
                    call.argExpr("vertical", -1) != null -> base.padding(
                    horizontal = dp("horizontal", -1),
                    vertical = dp("vertical", -1)
                )
                call.args.size > 1 || call.argExpr("start", -1) != null ||
                    call.argExpr("top", -1) != null -> base.padding(
                    start = dp("start", 0), top = dp("top", 1),
                    end = dp("end", 2), bottom = dp("bottom", 3)
                )
                else -> base.padding(dpValue(first))
            }
        }
        "fillMaxWidth" -> base.fillMaxWidth(
            floatValue(value("fraction", 0)).takeIf { it > 0f } ?: 1f
        )
        "fillMaxHeight" -> base.fillMaxHeight(
            floatValue(value("fraction", 0)).takeIf { it > 0f } ?: 1f
        )
        "fillMaxSize" -> base.fillMaxSize(
            floatValue(value("fraction", 0)).takeIf { it > 0f } ?: 1f
        )
        "width" -> base.width(dp("width", 0))
        "height" -> base.height(dp("height", 0))
        "size" -> if (call.args.size >= 2) {
            base.size(dp("width", 0), dp("height", 1))
        } else {
            base.size(dp("size", 0))
        }
        "requiredWidth" -> base.requiredWidth(dp("width", 0))
        "requiredHeight" -> base.requiredHeight(dp("height", 0))
        "requiredSize" -> if (call.args.size >= 2) {
            base.requiredSize(dp("width", 0), dp("height", 1))
        } else {
            base.requiredSize(dp("size", 0))
        }
        "widthIn" -> base.widthIn(
            min = dpValue(value("min", 0), Dp.Unspecified),
            max = dpValue(value("max", 1), Dp.Unspecified)
        )
        "heightIn" -> base.heightIn(
            min = dpValue(value("min", 0), Dp.Unspecified),
            max = dpValue(value("max", 1), Dp.Unspecified)
        )
        "defaultMinSize" -> base.defaultMinSize(
            minWidth = dp("minWidth", 0), minHeight = dp("minHeight", 1)
        )
        "background" -> {
            val colorOrBrush = value("color", 0) ?: value("brush", 0)
            val shape = (value("shape", 1) as? Shape) ?: RectangleShape
            when (colorOrBrush) {
                is Brush -> base.background(colorOrBrush, shape)
                is Color -> base.background(colorOrBrush, shape)
                else -> base
            }
        }
        "clip" -> base.clip((value("shape", 0) as? Shape) ?: RectangleShape)
        "border" -> {
            val color = value("color", 1) as? Color ?: Color.Gray
            val shape = (value("shape", 2) as? Shape) ?: RectangleShape
            base.border(dp("width", 0).takeIf { it > 0.dp } ?: 1.dp, color, shape)
        }
        "clickable", "combinedClickable" -> base.clickable {
            lambda?.let { execLambda(it, emptyList(), program) }
        }
        "alpha" -> base.alpha(floatValue(value("alpha", 0)))
        "rotate" -> base.rotate(floatValue(value("degrees", 0)))
        "scale" -> if (call.args.size >= 2) {
            base.scale(floatValue(value("scaleX", 0)), floatValue(value("scaleY", 1)))
        } else {
            base.scale(floatValue(value("scale", 0)).takeIf { it != 0f } ?: 1f)
        }
        "offset" -> base.offset(x = dp("x", 0), y = dp("y", 1))
        "aspectRatio" -> base.aspectRatio(
            floatValue(value("ratio", 0)).takeIf { it > 0f } ?: 1f
        )
        "wrapContentWidth" -> base.wrapContentWidth()
        "wrapContentHeight" -> base.wrapContentHeight()
        "wrapContentSize" -> base.wrapContentSize()
        "verticalScroll" -> {
            val state = value("state", 0) as? ScrollState
                ?: env.runtime.scrollStates.getOrPut(call.toString()) { ScrollState(0) }
            base.verticalScroll(state)
        }
        "horizontalScroll" -> {
            val state = value("state", 0) as? ScrollState
                ?: env.runtime.scrollStates.getOrPut(call.toString()) { ScrollState(0) }
            base.horizontalScroll(state)
        }
        "shadow" -> base.shadow(
            elevation = dp("elevation", 0),
            shape = (value("shape", 1) as? Shape) ?: RectangleShape,
            clip = truthy(value("clip", 2))
        )
        "zIndex" -> base.zIndex(floatValue(value("zIndex", 0)))
        "graphicsLayer" -> {
            val values = mutableMapOf<String, Any?>()
            lambda?.body?.forEach { statement ->
                if (statement is AssignStmt) {
                    values[statement.name] =
                        statement.value?.let { eval(it, env, program) }
                }
            }
            base.graphicsLayer {
                rotationZ = floatValue(values["rotationZ"])
                rotationX = floatValue(values["rotationX"])
                rotationY = floatValue(values["rotationY"])
                scaleX = floatValue(values["scaleX"]).takeIf { it != 0f } ?: 1f
                scaleY = floatValue(values["scaleY"]).takeIf { it != 0f } ?: 1f
                alpha = floatValue(values["alpha"]).takeIf { it != 0f } ?: 1f
                translationX = floatValue(values["translationX"])
                translationY = floatValue(values["translationY"])
            }
        }
        "layout" -> base.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        }
        "then" -> {
            val other = value("other", 0)
            if (other is Modifier) base.then(other) else base
        }
        else -> base
    }
}
