package id.compose.cepat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

fun programSignature(program: Program): String {
    val out = StringBuilder()
    program.functions.forEach { function ->
        out.append(function.name).append(';')
        collectStatementsSignature(function.body, out)
    }
    return out.toString()
}

private fun collectStatementsSignature(statements: List<Stmt>, out: StringBuilder) {
    statements.forEach { statement ->
        when (statement) {
            is DeclStmt -> if (statement.isState) {
                out.append(statement.name).append('=')
                    .append(statement.init.toString()).append(';')
            }
            is ForStmt -> collectStatementsSignature(statement.body, out)
            is WhileStmt -> collectStatementsSignature(statement.body, out)
            is ExprStmt -> collectExprSignature(statement.expr, out)
            else -> Unit
        }
    }
}

private fun collectExprSignature(expr: Expr, out: StringBuilder) {
    when (expr) {
        is CallExpr -> {
            expr.args.forEach { collectExprSignature(it.value, out) }
            expr.trailing?.let { collectStatementsSignature(it.body, out) }
        }
        is LambdaExpr -> collectStatementsSignature(expr.body, out)
        is IfExpr -> {
            collectStatementsSignature(expr.thenBody, out)
            collectStatementsSignature(expr.elseBody, out)
        }
        is WhenExpr -> expr.branches.forEach {
            collectStatementsSignature(it.body, out)
        }
        is BinaryExpr -> {
            collectExprSignature(expr.left, out)
            collectExprSignature(expr.right, out)
        }
        is MemberExpr -> collectExprSignature(expr.target, out)
        is UnaryExpr -> collectExprSignature(expr.expr, out)
        is IndexExpr -> collectExprSignature(expr.target, out)
        else -> Unit
    }
}

@Composable
fun RenderProgram(program: Program, runtime: Runtime) {
    val scheme = MaterialTheme.colorScheme
    runtime.themeColors = mapOf(
        "primary" to scheme.primary, "onPrimary" to scheme.onPrimary,
        "primaryContainer" to scheme.primaryContainer,
        "onPrimaryContainer" to scheme.onPrimaryContainer,
        "inversePrimary" to scheme.inversePrimary,
        "secondary" to scheme.secondary, "onSecondary" to scheme.onSecondary,
        "secondaryContainer" to scheme.secondaryContainer,
        "onSecondaryContainer" to scheme.onSecondaryContainer,
        "tertiary" to scheme.tertiary, "onTertiary" to scheme.onTertiary,
        "tertiaryContainer" to scheme.tertiaryContainer,
        "onTertiaryContainer" to scheme.onTertiaryContainer,
        "background" to scheme.background, "onBackground" to scheme.onBackground,
        "surface" to scheme.surface, "onSurface" to scheme.onSurface,
        "surfaceVariant" to scheme.surfaceVariant,
        "onSurfaceVariant" to scheme.onSurfaceVariant,
        "surfaceTint" to scheme.surfaceTint,
        "inverseSurface" to scheme.inverseSurface,
        "inverseOnSurface" to scheme.inverseOnSurface,
        "error" to scheme.error, "onError" to scheme.onError,
        "errorContainer" to scheme.errorContainer,
        "onErrorContainer" to scheme.onErrorContainer,
        "outline" to scheme.outline, "outlineVariant" to scheme.outlineVariant,
        "scrim" to scheme.scrim,
        "surfaceBright" to scheme.surfaceBright, "surfaceDim" to scheme.surfaceDim,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh,
        "surfaceContainerHighest" to scheme.surfaceContainerHighest,
        "surfaceContainerLow" to scheme.surfaceContainerLow,
        "surfaceContainerLowest" to scheme.surfaceContainerLowest
    )
    val type = MaterialTheme.typography
    runtime.textStyles = mapOf(
        "displayLarge" to type.displayLarge, "displayMedium" to type.displayMedium,
        "displaySmall" to type.displaySmall,
        "headlineLarge" to type.headlineLarge, "headlineMedium" to type.headlineMedium,
        "headlineSmall" to type.headlineSmall,
        "titleLarge" to type.titleLarge, "titleMedium" to type.titleMedium,
        "titleSmall" to type.titleSmall,
        "bodyLarge" to type.bodyLarge, "bodyMedium" to type.bodyMedium,
        "bodySmall" to type.bodySmall,
        "labelLarge" to type.labelLarge, "labelMedium" to type.labelMedium,
        "labelSmall" to type.labelSmall
    )
    val entry = program.entry
    if (entry == null) {
        Text("Tidak ada fungsi yang bisa dirender", Modifier.padding(16.dp))
    } else {
        RenderFunction(entry, emptyMap(), null, Env(runtime), program)
    }
}

@Composable
private fun RenderFunction(
    function: FunctionDef,
    values: Map<String, Any?>,
    content: LambdaValue?,
    env: Env,
    program: Program
) {
    if (env.runtime.depth > 60) {
        Text("Rekursi terlalu dalam", color = MaterialTheme.colorScheme.error)
        return
    }
    val child = env.child(values)
    if (content != null) child.locals["content"] = content
    env.runtime.depth++
    RenderStatements(function.body, child, program)
    env.runtime.depth--
}

@Composable
private fun RenderStatements(statements: List<Stmt>, env: Env, program: Program) {
    statements.forEach { RenderStatement(it, env, program) }
}

@Composable
private fun RenderStatement(statement: Stmt, env: Env, program: Program) {
    when (statement) {
        is DeclStmt -> execStatement(statement, env, program)
        is AssignStmt -> execStatement(statement, env, program)
        is ExprStmt -> RenderExpr(statement.expr, env, program)
        is ForStmt -> {
            val values = iterableValues(eval(statement.iterable, env, program))
            values.take(500).forEach { value ->
                val child = env.child(mapOf(statement.item to value, "it" to value))
                RenderStatements(statement.body, child, program)
            }
        }
        is WhileStmt -> {
            var count = 0
            while (truthy(eval(statement.cond, env, program)) && count < 100) {
                RenderStatements(statement.body, env, program)
                count++
            }
        }
        is ReturnStmt -> statement.expr?.let { RenderExpr(it, env, program) }
    }
}

@Composable
private fun ColumnScope.RenderColumnStatements(
    statements: List<Stmt>,
    env: Env,
    program: Program
) {
    statements.forEach { statement ->
        when {
            statement is ForStmt -> {
                val values = iterableValues(eval(statement.iterable, env, program))
                values.take(500).forEach { value ->
                    val child = env.child(mapOf(statement.item to value, "it" to value))
                    RenderColumnStatements(statement.body, child, program)
                }
            }
            statement is ExprStmt && statement.expr is CallExpr -> {
                val call = statement.expr
                val weight = weightValue(call, env, program)
                val align = alignValue(call, env, program) as? Alignment.Horizontal
                when {
                    weight != null -> Box(Modifier.weight(weight)) {
                        RenderStatement(statement, env, program)
                    }
                    align != null -> Box(Modifier.align(align)) {
                        RenderStatement(statement, env, program)
                    }
                    else -> RenderStatement(statement, env, program)
                }
            }
            else -> RenderStatement(statement, env, program)
        }
    }
}

@Composable
private fun RowScope.RenderRowStatements(
    statements: List<Stmt>,
    env: Env,
    program: Program
) {
    statements.forEach { statement ->
        when {
            statement is ForStmt -> {
                val values = iterableValues(eval(statement.iterable, env, program))
                values.take(500).forEach { value ->
                    val child = env.child(mapOf(statement.item to value, "it" to value))
                    RenderRowStatements(statement.body, child, program)
                }
            }
            statement is ExprStmt && statement.expr is CallExpr -> {
                val call = statement.expr
                val weight = weightValue(call, env, program)
                val align = alignValue(call, env, program) as? Alignment.Vertical
                when {
                    weight != null -> Box(Modifier.weight(weight)) {
                        RenderStatement(statement, env, program)
                    }
                    align != null -> Box(Modifier.align(align)) {
                        RenderStatement(statement, env, program)
                    }
                    else -> RenderStatement(statement, env, program)
                }
            }
            else -> RenderStatement(statement, env, program)
        }
    }
}

@Composable
private fun BoxScope.RenderBoxStatements(
    statements: List<Stmt>,
    env: Env,
    program: Program
) {
    statements.forEach { statement ->
        when {
            statement is ForStmt -> {
                val values = iterableValues(eval(statement.iterable, env, program))
                values.take(500).forEach { value ->
                    val child = env.child(mapOf(statement.item to value, "it" to value))
                    RenderBoxStatements(statement.body, child, program)
                }
            }
            statement is ExprStmt && statement.expr is CallExpr -> {
                val align = alignValue(statement.expr, env, program) as? Alignment
                if (align != null) {
                    Box(Modifier.align(align)) {
                        RenderStatement(statement, env, program)
                    }
                } else {
                    RenderStatement(statement, env, program)
                }
            }
            else -> RenderStatement(statement, env, program)
        }
    }
}

private fun modifierExpr(call: CallExpr): Expr? =
    call.args.firstOrNull { it.name == "modifier" }?.value
        ?: call.args.firstOrNull {
            val path = memberPath(it.value)
            path == "Modifier" || path?.startsWith("Modifier.") == true
        }?.value

private fun findModifierCall(expr: Expr?, method: String): CallExpr? = when (expr) {
    is CallExpr -> {
        val target = expr.target
        if (target is MemberExpr && target.name == method) expr
        else if (target is MemberExpr) findModifierCall(target.target, method)
        else null
    }
    is MemberExpr -> findModifierCall(expr.target, method)
    else -> null
}

private fun weightValue(call: CallExpr, env: Env, program: Program): Float? {
    val weightCall = findModifierCall(modifierExpr(call), "weight") ?: return null
    val value = weightCall.evalArg("weight", 0, env, program)
    return floatValue(value).takeIf { it > 0f }
}

private fun alignValue(call: CallExpr, env: Env, program: Program): Any? {
    val alignCall = findModifierCall(modifierExpr(call), "align") ?: return null
    return alignCall.evalArg("alignment", 0, env, program)
}

private fun modifierOf(call: CallExpr, env: Env, program: Program): Modifier {
    val expr = modifierExpr(call) ?: return Modifier
    val path = memberPath(expr)
    return if (path == "Modifier" || path?.startsWith("Modifier.") == true) {
        evalModifier(expr, env, program)
    } else {
        eval(expr, env, program) as? Modifier ?: Modifier
    }
}

private fun valueOf(
    call: CallExpr, name: String, index: Int, env: Env, program: Program
): Any? = call.evalArg(name, index, env, program)

private fun boolOf(
    call: CallExpr, name: String, index: Int, env: Env, program: Program,
    default: Boolean
): Boolean {
    val value = valueOf(call, name, index, env, program) ?: return default
    return truthy(value)
}

private class Content(
    val lambda: LambdaExpr?,
    val value: LambdaValue?,
    val env: Env
)

private fun contentOf(
    call: CallExpr, env: Env, program: Program, name: String = "content"
): Content? {
    val lambda = call.trailing ?: (call.argExpr(name, -1) as? LambdaExpr)
    if (lambda != null) return Content(lambda, null, env)
    val arg = call.argExpr(name, -1) ?: return null
    val value = eval(arg, env, program) as? LambdaValue ?: return null
    return Content(null, value, env)
}

private fun lambdaOf(
    call: CallExpr, env: Env, program: Program, name: String
): LambdaValue? {
    val lambda = call.argExpr(name, -1) as? LambdaExpr
    if (lambda != null) return LambdaValue(lambda.params, lambda.body, env)
    val arg = call.argExpr(name, -1) ?: return null
    return eval(arg, env, program) as? LambdaValue
}

@Composable
private fun RenderContent(
    content: Content?,
    program: Program,
    values: List<Any?> = emptyList()
) {
    if (content == null) return
    if (content.lambda != null) {
        val child = content.env.child()
        bindLambdaParams(child, content.lambda.params, values)
        RenderStatements(content.lambda.body, child, program)
    } else if (content.value != null) {
        val child = content.value.env.child()
        bindLambdaParams(child, content.value.params, values)
        RenderStatements(content.value.body, child, program)
    }
}

private fun bindLambdaParams(env: Env, params: List<String>, values: List<Any?>) {
    if (params.isEmpty()) {
        env.locals["it"] = values.firstOrNull()
    } else {
        params.forEachIndexed { index, param ->
            env.locals[param] = values.getOrNull(index)
        }
        env.locals["it"] = values.firstOrNull()
    }
}

@Composable
private fun ColumnScope.RenderContentInColumn(content: Content?, program: Program) {
    if (content?.lambda != null) {
        val child = content.env.child()
        bindLambdaParams(child, content.lambda.params, emptyList())
        RenderColumnStatements(content.lambda.body, child, program)
    } else {
        RenderContent(content, program)
    }
}

@Composable
private fun RowScope.RenderContentInRow(content: Content?, program: Program) {
    if (content?.lambda != null) {
        val child = content.env.child()
        bindLambdaParams(child, content.lambda.params, emptyList())
        RenderRowStatements(content.lambda.body, child, program)
    } else {
        RenderContent(content, program)
    }
}

@Composable
private fun BoxScope.RenderContentInBox(content: Content?, program: Program) {
    if (content?.lambda != null) {
        val child = content.env.child()
        bindLambdaParams(child, content.lambda.params, emptyList())
        RenderBoxStatements(content.lambda.body, child, program)
    } else {
        RenderContent(content, program)
    }
}

@Composable
private fun RenderExpr(expr: Expr, env: Env, program: Program) {
    when (expr) {
        is CallExpr -> RenderCall(expr, env, program)
        is IfExpr -> {
            val body = if (truthy(eval(expr.cond, env, program))) {
                expr.thenBody
            } else {
                expr.elseBody
            }
            RenderStatements(body, env, program)
        }
        is WhenExpr -> {
            val subject = expr.subject?.let { eval(it, env, program) }
            val branch = expr.branches.firstOrNull { candidate ->
                candidate.conditions == null || candidate.conditions.any { condition ->
                    if (expr.subject == null) truthy(eval(condition, env, program))
                    else valuesEqual(subject, eval(condition, env, program))
                }
            }
            branch?.let { RenderStatements(it.body, env, program) }
        }
        else -> eval(expr, env, program)
    }
}

@Composable
private fun RenderCall(call: CallExpr, env: Env, program: Program) {
    val name = when (val target = call.target) {
        is NameExpr -> target.id
        is MemberExpr -> target.name
        else -> null
    } ?: run {
        eval(call, env, program)
        return
    }

    if (call.target is NameExpr && program.byName.containsKey(name)) {
        val function = program.byName.getValue(name)
        val values = mutableMapOf<String, Any?>()
        var content: LambdaValue? = null
        function.params.forEachIndexed { index, param ->
            val arg = call.argExpr(param.name, index)
            when {
                arg is LambdaExpr -> {
                    val lambda = LambdaValue(arg.params, arg.body, env)
                    values[param.name] = lambda
                    if (param.name == "content") content = lambda
                }
                arg != null -> values[param.name] = eval(arg, env, program)
                param.default != null ->
                    values[param.name] = eval(param.default, env, program)
            }
        }
        if (call.trailing != null) {
            val lambda = LambdaValue(call.trailing.params, call.trailing.body, env)
            content = lambda
            val contentParam = function.params.lastOrNull { it.name == "content" }
                ?: function.params.lastOrNull()
            if (contentParam != null && !values.containsKey(contentParam.name)) {
                values[contentParam.name] = lambda
            }
        }
        RenderFunction(function, values, content, env, program)
        return
    }

    if (call.target is MemberExpr && (name == "forEach" || name == "forEachIndexed")) {
        val receiver = eval(call.target.target, env, program)
        val content = contentOf(call, env, program)
        iterableValues(receiver).take(500).forEachIndexed { index, item ->
            if (name == "forEachIndexed") {
                RenderContent(content, program, listOf(index, item))
            } else {
                RenderContent(content, program, listOf(item))
            }
        }
        return
    }

    val modifier = modifierOf(call, env, program)
    val content = contentOf(call, env, program)

    when (name) {
        "Text", "BasicText" -> {
            val text = formatValue(
                valueOf(call, "text", 0, env, program)
                    ?: valueOf(call, "value", 0, env, program)
            )
            val style = textStyleOf(call, env, program)
            if (name == "BasicText") {
                BasicText(text = text, modifier = modifier, style = style)
            } else {
                Text(
                    text = text,
                    modifier = modifier,
                    color = valueOf(call, "color", -1, env, program) as? Color
                        ?: Color.Unspecified,
                    fontSize = valueOf(call, "fontSize", -1, env, program) as? TextUnit
                        ?: TextUnit.Unspecified,
                    fontStyle = valueOf(call, "fontStyle", -1, env, program) as? FontStyle,
                    fontWeight = valueOf(call, "fontWeight", -1, env, program) as? FontWeight,
                    fontFamily = fontFamilyOf(call, env, program),
                    letterSpacing = valueOf(call, "letterSpacing", -1, env, program)
                        as? TextUnit ?: TextUnit.Unspecified,
                    textAlign = valueOf(call, "textAlign", -1, env, program) as? TextAlign,
                    lineHeight = valueOf(call, "lineHeight", -1, env, program)
                        as? TextUnit ?: TextUnit.Unspecified,
                    overflow = if (call.argExpr("overflow", -1)
                            ?.let { memberPath(it) }?.contains("Ellipsis") == true
                    ) TextOverflow.Ellipsis else TextOverflow.Clip,
                    maxLines = valueOf(call, "maxLines", -1, env, program)
                        ?.let { intValue(it) } ?: Int.MAX_VALUE,
                    style = style
                )
            }
        }
        "Column", "FlowColumn" -> Column(
            modifier = modifier,
            verticalArrangement = valueOf(
                call, "verticalArrangement", -1, env, program
            ) as? Arrangement.Vertical ?: Arrangement.Top,
            horizontalAlignment = valueOf(
                call, "horizontalAlignment", -1, env, program
            ) as? Alignment.Horizontal ?: Alignment.Start
        ) { RenderContentInColumn(content, program) }
        "Row", "FlowRow" -> Row(
            modifier = modifier,
            horizontalArrangement = valueOf(
                call, "horizontalArrangement", -1, env, program
            ) as? Arrangement.Horizontal ?: Arrangement.Start,
            verticalAlignment = valueOf(
                call, "verticalAlignment", -1, env, program
            ) as? Alignment.Vertical ?: Alignment.Top
        ) { RenderContentInRow(content, program) }
        "Box", "BoxWithConstraints" -> Box(
            modifier = modifier,
            contentAlignment = valueOf(
                call, "contentAlignment", -1, env, program
            ) as? Alignment ?: Alignment.TopStart
        ) {
            if (name == "BoxWithConstraints" && content?.lambda != null) {
                val child = content.env.child(
                    mapOf(
                        "maxWidth" to 360.dp, "maxHeight" to 640.dp,
                        "minWidth" to 0.dp, "minHeight" to 0.dp
                    )
                )
                RenderBoxStatements(content.lambda.body, child, program)
            } else {
                RenderContentInBox(content, program)
            }
        }
        "Spacer" -> Spacer(modifier)
        "Button", "OutlinedButton", "TextButton", "ElevatedButton", "FilledTonalButton" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val enabled = boolOf(call, "enabled", -1, env, program, true)
            val shape = valueOf(call, "shape", -1, env, program) as? Shape
            val padding = valueOf(call, "contentPadding", -1, env, program)
                as? PaddingValues
            val click: () -> Unit = {
                onClick?.let { execLambda(it, emptyList(), program) }
            }
            val buttonContent: @Composable RowScope.() -> Unit = {
                if (content != null) RenderContentInRow(content, program)
                else Text(formatValue(valueOf(call, "text", 0, env, program)))
            }
            when (name) {
                "OutlinedButton" -> OutlinedButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    shape = shape ?: RoundedCornerShape(50),
                    contentPadding = padding ?: PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    content = buttonContent
                )
                "TextButton" -> TextButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    shape = shape ?: RoundedCornerShape(50),
                    contentPadding = padding ?: PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    content = buttonContent
                )
                "ElevatedButton" -> ElevatedButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    shape = shape ?: RoundedCornerShape(50),
                    contentPadding = padding ?: PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    content = buttonContent
                )
                "FilledTonalButton" -> FilledTonalButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    shape = shape ?: RoundedCornerShape(50),
                    contentPadding = padding ?: PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    content = buttonContent
                )
                else -> Button(
                    onClick = click, modifier = modifier, enabled = enabled,
                    shape = shape ?: RoundedCornerShape(50),
                    contentPadding = padding ?: PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    content = buttonContent
                )
            }
        }
        "IconButton", "FilledIconButton", "FilledTonalIconButton", "OutlinedIconButton" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val enabled = boolOf(call, "enabled", -1, env, program, true)
            val click: () -> Unit = {
                onClick?.let { execLambda(it, emptyList(), program) }
            }
            val iconContent: @Composable () -> Unit = {
                RenderContent(content, program)
            }
            when (name) {
                "FilledIconButton" -> FilledIconButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    content = iconContent
                )
                "FilledTonalIconButton" -> FilledTonalIconButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    content = iconContent
                )
                "OutlinedIconButton" -> OutlinedIconButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    content = iconContent
                )
                else -> IconButton(
                    onClick = click, modifier = modifier, enabled = enabled,
                    content = iconContent
                )
            }
        }
        "FloatingActionButton", "SmallFloatingActionButton", "LargeFloatingActionButton" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val click: () -> Unit = {
                onClick?.let { execLambda(it, emptyList(), program) }
            }
            when (name) {
                "SmallFloatingActionButton" -> SmallFloatingActionButton(
                    onClick = click, modifier = modifier
                ) { RenderContent(content, program) }
                "LargeFloatingActionButton" -> LargeFloatingActionButton(
                    onClick = click, modifier = modifier
                ) { RenderContent(content, program) }
                else -> FloatingActionButton(
                    onClick = click, modifier = modifier
                ) { RenderContent(content, program) }
            }
        }
        "ExtendedFloatingActionButton" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            ExtendedFloatingActionButton(
                onClick = {
                    onClick?.let { execLambda(it, emptyList(), program) }
                },
                modifier = modifier,
                icon = { RenderContent(contentOf(call, env, program, "icon"), program) },
                text = {
                    val textContent = contentOf(call, env, program, "text")
                    if (textContent != null) RenderContent(textContent, program)
                    else RenderContent(content, program)
                }
            )
        }
        "Card", "ElevatedCard", "OutlinedCard" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val cardModifier = if (onClick != null) {
                modifier.clickable { execLambda(onClick, emptyList(), program) }
            } else modifier
            val shape = valueOf(call, "shape", -1, env, program) as? Shape
                ?: RoundedCornerShape(12.dp)
            when (name) {
                "ElevatedCard" -> ElevatedCard(
                    modifier = cardModifier, shape = shape
                ) { RenderContentInColumn(content, program) }
                "OutlinedCard" -> OutlinedCard(
                    modifier = cardModifier, shape = shape
                ) { RenderContentInColumn(content, program) }
                else -> Card(
                    modifier = cardModifier, shape = shape
                ) { RenderContentInColumn(content, program) }
            }
        }
        "Surface" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val surfaceModifier = if (onClick != null) {
                modifier.clickable { execLambda(onClick, emptyList(), program) }
            } else modifier
            Surface(
                modifier = surfaceModifier,
                shape = valueOf(call, "shape", -1, env, program) as? Shape
                    ?: RoundedCornerShape(0.dp),
                color = valueOf(call, "color", -1, env, program) as? Color
                    ?: MaterialTheme.colorScheme.surface,
                contentColor = valueOf(call, "contentColor", -1, env, program) as? Color
                    ?: MaterialTheme.colorScheme.onSurface,
                tonalElevation = dpValue(valueOf(call, "tonalElevation", -1, env, program)),
                shadowElevation = dpValue(valueOf(call, "shadowElevation", -1, env, program))
            ) {
                Box { RenderContentInBox(content, program) }
            }
        }
        "Scaffold" -> {
            Box(if (modifier == Modifier) Modifier.fillMaxSize() else modifier) {
                Column(Modifier.fillMaxSize()) {
                    RenderContent(contentOf(call, env, program, "topBar"), program)
                    Box(Modifier.weight(1f)) {
                        RenderContent(content, program, listOf(PaddingValues(0.dp)))
                    }
                    RenderContent(contentOf(call, env, program, "bottomBar"), program)
                }
                val fab = contentOf(call, env, program, "floatingActionButton")
                if (fab != null) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    ) { RenderContent(fab, program) }
                }
            }
        }
        "TopAppBar", "CenterAlignedTopAppBar", "MediumTopAppBar", "LargeTopAppBar" -> {
            Surface(
                modifier = modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RenderContent(contentOf(call, env, program, "navigationIcon"), program)
                    Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        RenderContent(contentOf(call, env, program, "title"), program)
                    }
                    RenderContent(contentOf(call, env, program, "actions"), program)
                }
            }
        }
        "BottomAppBar" -> Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RenderContent(contentOf(call, env, program, "actions"), program)
                RenderContent(content, program)
                RenderContent(
                    contentOf(call, env, program, "floatingActionButton"), program
                )
            }
        }
        "NavigationBar" -> Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) { RenderContentInRow(content, program) }
        }
        "NavigationRail" -> Surface(
            modifier = modifier.fillMaxHeight(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp
        ) {
            Column(
                Modifier.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) { RenderContentInColumn(content, program) }
        }
        "NavigationBarItem", "NavigationRailItem" -> {
            val selected = boolOf(call, "selected", 0, env, program, false)
            val onClick = lambdaOf(call, env, program, "onClick")
            val itemModifier = modifier
                .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else Color.Transparent,
                    RoundedCornerShape(16.dp)
                )
                .clickable {
                    onClick?.let { execLambda(it, emptyList(), program) }
                }
                .padding(horizontal = 16.dp, vertical = 6.dp)
            Column(
                modifier = itemModifier,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RenderContent(contentOf(call, env, program, "icon"), program)
                RenderContent(contentOf(call, env, program, "label"), program)
            }
        }
        "TabRow", "ScrollableTabRow" -> Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(Modifier.fillMaxWidth()) { RenderContentInRow(content, program) }
        }
        "Tab" -> {
            val selected = boolOf(call, "selected", 0, env, program, false)
            val onClick = lambdaOf(call, env, program, "onClick")
            Column(
                modifier = modifier
                    .clickable {
                        onClick?.let { execLambda(it, emptyList(), program) }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RenderContent(contentOf(call, env, program, "icon"), program)
                RenderContent(contentOf(call, env, program, "text"), program)
                if (selected) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().height(3.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        "TextField", "OutlinedTextField" -> {
            val value = formatValue(valueOf(call, "value", 0, env, program))
            val onValueChange = lambdaOf(call, env, program, "onValueChange")
            val label = contentOf(call, env, program, "label")
            val placeholder = contentOf(call, env, program, "placeholder")
            val leading = contentOf(call, env, program, "leadingIcon")
            val trailing = contentOf(call, env, program, "trailingIcon")
            val supporting = contentOf(call, env, program, "supportingText")
            val labelContent: (@Composable () -> Unit)? =
                if (label != null) ({ RenderContent(label, program) }) else null
            val placeholderContent: (@Composable () -> Unit)? =
                if (placeholder != null) ({ RenderContent(placeholder, program) }) else null
            val leadingContent: (@Composable () -> Unit)? =
                if (leading != null) ({ RenderContent(leading, program) }) else null
            val trailingContent: (@Composable () -> Unit)? =
                if (trailing != null) ({ RenderContent(trailing, program) }) else null
            val supportingContent: (@Composable () -> Unit)? =
                if (supporting != null) ({ RenderContent(supporting, program) }) else null
            val change: (String) -> Unit = { newValue ->
                onValueChange?.let { execLambda(it, listOf(newValue), program) }
            }
            if (name == "OutlinedTextField") {
                OutlinedTextField(
                    value = value,
                    onValueChange = change,
                    modifier = modifier,
                    enabled = boolOf(call, "enabled", -1, env, program, true),
                    readOnly = boolOf(call, "readOnly", -1, env, program, false),
                    label = labelContent,
                    placeholder = placeholderContent,
                    leadingIcon = leadingContent,
                    trailingIcon = trailingContent,
                    supportingText = supportingContent,
                    isError = boolOf(call, "isError", -1, env, program, false),
                    singleLine = boolOf(call, "singleLine", -1, env, program, false),
                    maxLines = valueOf(call, "maxLines", -1, env, program)
                        ?.let { intValue(it) } ?: Int.MAX_VALUE
                )
            } else {
                TextField(
                    value = value,
                    onValueChange = change,
                    modifier = modifier,
                    enabled = boolOf(call, "enabled", -1, env, program, true),
                    readOnly = boolOf(call, "readOnly", -1, env, program, false),
                    label = labelContent,
                    placeholder = placeholderContent,
                    leadingIcon = leadingContent,
                    trailingIcon = trailingContent,
                    supportingText = supportingContent,
                    isError = boolOf(call, "isError", -1, env, program, false),
                    singleLine = boolOf(call, "singleLine", -1, env, program, false),
                    maxLines = valueOf(call, "maxLines", -1, env, program)
                        ?.let { intValue(it) } ?: Int.MAX_VALUE
                )
            }
        }
        "Switch" -> {
            val onCheckedChange = lambdaOf(call, env, program, "onCheckedChange")
            Switch(
                checked = boolOf(call, "checked", 0, env, program, false),
                onCheckedChange = if (onCheckedChange == null) null else { checked ->
                    execLambda(onCheckedChange, listOf(checked), program)
                },
                modifier = modifier,
                enabled = boolOf(call, "enabled", -1, env, program, true)
            )
        }
        "Checkbox" -> {
            val onCheckedChange = lambdaOf(call, env, program, "onCheckedChange")
            Checkbox(
                checked = boolOf(call, "checked", 0, env, program, false),
                onCheckedChange = if (onCheckedChange == null) null else { checked ->
                    execLambda(onCheckedChange, listOf(checked), program)
                },
                modifier = modifier,
                enabled = boolOf(call, "enabled", -1, env, program, true)
            )
        }
        "RadioButton" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            RadioButton(
                selected = boolOf(call, "selected", 0, env, program, false),
                onClick = if (onClick == null) null else {
                    { execLambda(onClick, emptyList(), program) }
                },
                modifier = modifier,
                enabled = boolOf(call, "enabled", -1, env, program, true)
            )
        }
        "Slider", "RangeSlider" -> {
            val onValueChange = lambdaOf(call, env, program, "onValueChange")
            @Suppress("UNCHECKED_CAST")
            val range = valueOf(call, "valueRange", -1, env, program)
                as? ClosedFloatingPointRange<Float> ?: (0f..1f)
            Slider(
                value = floatValue(valueOf(call, "value", 0, env, program))
                    .coerceIn(range.start, range.endInclusive),
                onValueChange = { newValue ->
                    onValueChange?.let { execLambda(it, listOf(newValue), program) }
                },
                modifier = modifier,
                enabled = boolOf(call, "enabled", -1, env, program, true),
                valueRange = range,
                steps = valueOf(call, "steps", -1, env, program)
                    ?.let { intValue(it) } ?: 0
            )
        }
        "CircularProgressIndicator" -> {
            val progress = valueOf(call, "progress", -1, env, program)
            val color = valueOf(call, "color", -1, env, program) as? Color
                ?: MaterialTheme.colorScheme.primary
            val stroke = dpValue(
                valueOf(call, "strokeWidth", -1, env, program), 4.dp
            )
            if (progress is Number) {
                val value = progress.toFloat()
                CircularProgressIndicator(
                    progress = { value },
                    modifier = modifier,
                    color = color,
                    strokeWidth = stroke
                )
            } else {
                CircularProgressIndicator(
                    modifier = modifier, color = color, strokeWidth = stroke
                )
            }
        }
        "LinearProgressIndicator" -> {
            val progress = valueOf(call, "progress", -1, env, program)
            val color = valueOf(call, "color", -1, env, program) as? Color
                ?: MaterialTheme.colorScheme.primary
            if (progress is Number) {
                val value = progress.toFloat()
                LinearProgressIndicator(
                    progress = { value }, modifier = modifier, color = color
                )
            } else {
                LinearProgressIndicator(modifier = modifier, color = color)
            }
        }
        "HorizontalDivider", "Divider" -> HorizontalDivider(
            modifier = modifier,
            thickness = dpValue(valueOf(call, "thickness", -1, env, program), 1.dp),
            color = valueOf(call, "color", -1, env, program) as? Color
                ?: MaterialTheme.colorScheme.outlineVariant
        )
        "VerticalDivider" -> VerticalDivider(
            modifier = modifier,
            thickness = dpValue(valueOf(call, "thickness", -1, env, program), 1.dp),
            color = valueOf(call, "color", -1, env, program) as? Color
                ?: MaterialTheme.colorScheme.outlineVariant
        )
        "LazyColumn", "LazyVerticalGrid" -> {
            val scrollModifier = if (modifierExpr(call).toString().contains("verticalScroll")) {
                modifier
            } else {
                modifier.verticalScroll(rememberScrollState())
            }
            Column(
                modifier = scrollModifier,
                verticalArrangement = valueOf(
                    call, "verticalArrangement", -1, env, program
                ) as? Arrangement.Vertical ?: Arrangement.Top,
                horizontalAlignment = valueOf(
                    call, "horizontalAlignment", -1, env, program
                ) as? Alignment.Horizontal ?: Alignment.Start
            ) { RenderContentInColumn(content, program) }
        }
        "LazyRow", "LazyHorizontalGrid" -> {
            val modifierText = modifierExpr(call).toString()
            val bounded = modifierText.contains("fillMax") ||
                modifierText.contains("width") || modifierText.contains("size") ||
                modifierText.contains("weight")
            val scrollModifier = if (!bounded || modifierText.contains("horizontalScroll")) {
                modifier
            } else {
                modifier.horizontalScroll(rememberScrollState())
            }
            Row(
                modifier = scrollModifier,
                horizontalArrangement = valueOf(
                    call, "horizontalArrangement", -1, env, program
                ) as? Arrangement.Horizontal ?: Arrangement.Start,
                verticalAlignment = valueOf(
                    call, "verticalAlignment", -1, env, program
                ) as? Alignment.Vertical ?: Alignment.Top
            ) { RenderContentInRow(content, program) }
        }
        "item" -> RenderContent(content, program)
        "items", "itemsIndexed" -> {
            val source = valueOf(call, "items", 0, env, program)
                ?: valueOf(call, "count", 0, env, program)
            val values = if (source is Number) {
                (0 until source.toInt()).toList()
            } else {
                iterableValues(source)
            }
            values.take(500).forEachIndexed { index, item ->
                if (name == "itemsIndexed") {
                    RenderContent(content, program, listOf(index, item))
                } else {
                    RenderContent(content, program, listOf(item))
                }
            }
        }
        "repeat" -> {
            val count = intValue(valueOf(call, "times", 0, env, program))
            repeat(count.coerceIn(0, 500)) { index ->
                RenderContent(content, program, listOf(index))
            }
        }
        "Icon" -> {
            val iconPath = call.argExpr("imageVector", 0)?.let { memberPath(it) }
                ?: formatValue(valueOf(call, "contentDescription", 1, env, program))
            Text(
                text = iconEmoji(iconPath),
                modifier = modifier,
                color = valueOf(call, "tint", -1, env, program) as? Color
                    ?: Color.Unspecified,
                fontSize = 24.sp,
                textAlign = TextAlign.Center
            )
        }
        "Image", "AsyncImage" -> Box(
            modifier = modifier.background(
                MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)
            ),
            contentAlignment = Alignment.Center
        ) { Text("🖼️", fontSize = 32.sp) }
        "Canvas" -> Box(
            modifier.background(MaterialTheme.colorScheme.surfaceVariant)
        ) {}
        "AndroidView" -> Box(
            modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) { Text("AndroidView", fontSize = 12.sp) }
        "AlertDialog" -> {
            val onDismiss = lambdaOf(call, env, program, "onDismissRequest")
            val confirm = contentOf(call, env, program, "confirmButton")
            val dismiss = contentOf(call, env, program, "dismissButton")
            val title = contentOf(call, env, program, "title")
            val text = contentOf(call, env, program, "text")
            val icon = contentOf(call, env, program, "icon")
            val dismissContent: (@Composable () -> Unit)? =
                if (dismiss != null) ({ RenderContent(dismiss, program) }) else null
            val iconContent: (@Composable () -> Unit)? =
                if (icon != null) ({ RenderContent(icon, program) }) else null
            val titleContent: (@Composable () -> Unit)? =
                if (title != null) ({ RenderContent(title, program) }) else null
            val textContent: (@Composable () -> Unit)? =
                if (text != null) ({ RenderContent(text, program) }) else null
            AlertDialog(
                onDismissRequest = {
                    onDismiss?.let { execLambda(it, emptyList(), program) }
                },
                confirmButton = { RenderContent(confirm, program) },
                modifier = modifier,
                dismissButton = dismissContent,
                icon = iconContent,
                title = titleContent,
                text = textContent
            )
        }
        "Dialog" -> {
            val onDismiss = lambdaOf(call, env, program, "onDismissRequest")
            Dialog(onDismissRequest = {
                onDismiss?.let { execLambda(it, emptyList(), program) }
            }) {
                Surface(shape = RoundedCornerShape(16.dp)) {
                    Box(Modifier.padding(16.dp)) {
                        RenderContent(content, program)
                    }
                }
            }
        }
        "DropdownMenu" -> {
            val onDismiss = lambdaOf(call, env, program, "onDismissRequest")
            DropdownMenu(
                expanded = boolOf(call, "expanded", 0, env, program, false),
                onDismissRequest = {
                    onDismiss?.let { execLambda(it, emptyList(), program) }
                },
                modifier = modifier
            ) { RenderContentInColumn(content, program) }
        }
        "DropdownMenuItem" -> {
            val onClick = lambdaOf(call, env, program, "onClick")
            val leading = contentOf(call, env, program, "leadingIcon")
            val trailing = contentOf(call, env, program, "trailingIcon")
            val leadingContent: (@Composable () -> Unit)? =
                if (leading != null) ({ RenderContent(leading, program) }) else null
            val trailingContent: (@Composable () -> Unit)? =
                if (trailing != null) ({ RenderContent(trailing, program) }) else null
            DropdownMenuItem(
                text = {
                    RenderContent(contentOf(call, env, program, "text"), program)
                },
                onClick = {
                    onClick?.let { execLambda(it, emptyList(), program) }
                },
                modifier = modifier,
                leadingIcon = leadingContent,
                trailingIcon = trailingContent,
                enabled = boolOf(call, "enabled", -1, env, program, true)
            )
        }
        "Snackbar" -> Surface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { RenderContent(content, program) }
                RenderContent(contentOf(call, env, program, "action"), program)
            }
        }
        "AssistChip", "SuggestionChip", "FilterChip", "InputChip" -> {
            val selected = boolOf(call, "selected", -1, env, program, false)
            val onClick = lambdaOf(call, env, program, "onClick")
            Surface(
                modifier = modifier.clickable {
                    onClick?.let { execLambda(it, emptyList(), program) }
                },
                shape = RoundedCornerShape(8.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RenderContent(contentOf(call, env, program, "leadingIcon"), program)
                    RenderContent(contentOf(call, env, program, "label"), program)
                    RenderContent(contentOf(call, env, program, "trailingIcon"), program)
                }
            }
        }
        "Badge" -> Surface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            shape = CircleShape
        ) {
            Box(
                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) { RenderContent(content, program) }
        }
        "BadgedBox" -> Box(modifier) {
            RenderContent(content, program)
            Box(Modifier.align(Alignment.TopEnd)) {
                RenderContent(contentOf(call, env, program, "badge"), program)
            }
        }
        "ListItem" -> Row(
            modifier = modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RenderContent(contentOf(call, env, program, "leadingContent"), program)
            Column(Modifier.weight(1f)) {
                RenderContent(contentOf(call, env, program, "headlineContent"), program)
                RenderContent(contentOf(call, env, program, "supportingContent"), program)
            }
            RenderContent(contentOf(call, env, program, "trailingContent"), program)
        }
        "HorizontalPager", "VerticalPager" -> Box(modifier) {
            RenderContent(content, program, listOf(0))
        }
        "AnimatedVisibility" -> {
            if (boolOf(call, "visible", 0, env, program, true)) {
                RenderContent(content, program)
            }
        }
        "AnimatedContent", "Crossfade" -> {
            val target = valueOf(call, "targetState", 0, env, program)
            RenderContent(content, program, listOf(target))
        }
        "MaterialTheme" -> {
            val schemePath = call.argExpr("colorScheme", -1)?.let { memberPath(it) }
                ?: (valueOf(call, "colorScheme", -1, env, program) as? NamedObject)?.path
            when {
                schemePath?.contains("dark") == true ->
                    MaterialTheme(colorScheme = darkColorScheme()) {
                        RenderContent(content, program)
                    }
                schemePath?.contains("light") == true ->
                    MaterialTheme(colorScheme = lightColorScheme()) {
                        RenderContent(content, program)
                    }
                else -> RenderContent(content, program)
            }
        }
        "LaunchedEffect", "DisposableEffect", "SideEffect" -> {
            val keys = call.args.map { eval(it.value, env, program) }
            val effect = content
            LaunchedEffect(name, keys) {
                effect?.lambda?.let {
                    execLambda(LambdaValue(it.params, it.body, effect.env), emptyList(), program)
                }
                effect?.value?.let { execLambda(it, emptyList(), program) }
            }
        }
        "key", "CompositionLocalProvider", "ProvideTextStyle",
        "SelectionContainer", "DisableSelection" -> RenderContent(content, program)
        "println", "print", "delay", "launch", "async", "ensureActive" -> Unit
        "coroutineScope", "withContext", "supervisorScope" -> {
            content?.lambda?.let {
                execLambda(LambdaValue(it.params, it.body, env), emptyList(), program)
            }
        }
        else -> {
            val evaluated = eval(call, env, program)
            if (evaluated == null && content != null) {
                Column {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "⚠ $name belum didukung",
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    RenderContent(content, program)
                }
            } else if (evaluated == null && name.firstOrNull()?.isUpperCase() == true) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "⚠ $name belum didukung",
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

private fun textStyleOf(call: CallExpr, env: Env, program: Program): TextStyle {
    val arg = call.argExpr("style", -1) ?: return TextStyle.Default
    val evaluated = eval(arg, env, program)
    if (evaluated is TextStyle) return evaluated
    if (arg is CallExpr) {
        val name = when (val target = arg.target) {
            is NameExpr -> target.id
            is MemberExpr -> target.name
            else -> null
        }
        if (name == "TextStyle") {
            return TextStyle.Default.copy(
                color = arg.evalArg("color", -1, env, program) as? Color
                    ?: Color.Unspecified,
                fontSize = arg.evalArg("fontSize", -1, env, program) as? TextUnit
                    ?: TextUnit.Unspecified,
                fontWeight = arg.evalArg("fontWeight", -1, env, program) as? FontWeight,
                fontStyle = arg.evalArg("fontStyle", -1, env, program) as? FontStyle,
                textAlign = arg.evalArg("textAlign", -1, env, program) as? TextAlign
                    ?: TextAlign.Unspecified,
                lineHeight = arg.evalArg("lineHeight", -1, env, program) as? TextUnit
                    ?: TextUnit.Unspecified,
                letterSpacing = arg.evalArg("letterSpacing", -1, env, program) as? TextUnit
                    ?: TextUnit.Unspecified
            )
        }
    }
    return TextStyle.Default
}

private fun fontFamilyOf(call: CallExpr, env: Env, program: Program): FontFamily? {
    val path = call.argExpr("fontFamily", -1)?.let { memberPath(it) } ?: return null
    return when {
        path.contains("Monospace") -> FontFamily.Monospace
        path.contains("Serif") && !path.contains("SansSerif") -> FontFamily.Serif
        path.contains("SansSerif") -> FontFamily.SansSerif
        path.contains("Cursive") -> FontFamily.Cursive
        else -> null
    }
}

private fun iconEmoji(path: String): String {
    val name = path.substringAfterLast('.')
    return when (name) {
        "Favorite", "FavoriteBorder" -> "❤️"
        "Star", "StarBorder" -> "⭐"
        "Home" -> "🏠"
        "Search" -> "🔍"
        "Add" -> "➕"
        "Delete" -> "🗑️"
        "Check", "Done" -> "✓"
        "Close" -> "✕"
        "ArrowBack", "KeyboardArrowLeft" -> "←"
        "ArrowForward", "KeyboardArrowRight" -> "→"
        "KeyboardArrowDown" -> "⌄"
        "KeyboardArrowUp" -> "⌃"
        "Person", "AccountCircle" -> "👤"
        "Settings" -> "⚙️"
        "Menu" -> "☰"
        "MoreVert" -> "⋮"
        "MoreHoriz" -> "⋯"
        "Edit" -> "✏️"
        "Share" -> "↗"
        "Notifications" -> "🔔"
        "Email" -> "✉️"
        "Phone" -> "📞"
        "LocationOn", "Place" -> "📍"
        "DateRange" -> "📅"
        "ShoppingCart" -> "🛒"
        "Lock" -> "🔒"
        "Visibility" -> "👁️"
        "VisibilityOff" -> "🙈"
        "Refresh" -> "↻"
        "PlayArrow" -> "▶️"
        "Pause" -> "⏸️"
        "Info" -> "ℹ️"
        "Warning" -> "⚠️"
        "ThumbUp" -> "👍"
        "Send" -> "➤"
        "CameraAlt" -> "📷"
        "Image" -> "🖼️"
        "MusicNote" -> "🎵"
        "Download" -> "⬇️"
        "Upload" -> "⬆️"
        "ContentCopy" -> "⧉"
        "Code" -> "</>"
        else -> "◆"
    }
}
