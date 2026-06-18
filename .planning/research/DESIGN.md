# Зарядка v2 — Design & Motion Language

*Документ: визуальная система, язык движения, маскот, тактильная обратная связь.*
*Всё привязано к реальному коду в `app/src/main/java/com/lexeler/zaryad/`.*

---

## 1. Философия дизайна

**Одна посылка:** приложение должно *награждать* каждый маленький шаг, а не просто фиксировать его.

Три принципа из анализа Apple Fitness, Duolingo и Finch:

1. **Движение = обратная связь, не украшение.** Каждая анимация отвечает на действие пользователя или отражает изменение состояния. Idle-анимации минимальны.
2. **Физика, а не таймеры.** Пружины (`spring`) вместо `tween` там, где есть живой отклик (кнопки, кольца). `tween` остаётся только для плавных статичных переходов (загрузка экрана, таб-навигация).
3. **Момент закрытия колец — кульминация дня.** Все остальные анимации ведут к нему как к награде.

---

## 2. Цветовая система v2

### Базовая палитра (без изменений, уже в `Theme.kt`)

```
BgColor      #0B0E13   — фон приложения
SurfaceColor #151A21   — карточки, bottom bar
SurfaceHigh  #1E2530   — elevation +1
TextPrimary  #F2F5F7
TextSecondary #9AA4B2
outline      #2C3440
```

### Кольца и акцент (уже в коде, сохраняем)

```
RingExercise / Accent  #B5FF3A  — нео-лайм (главный)
RingStudy              #36D6E7  — циан
RingTeeth              #FF4D8D  — пинк
SportColor             #FFB23E  — оранжевый
```

### Акцентные темы (новое в v2)

Пользователь выбирает в Настройках одну из 5 тем. Меняются только три токена: `primary` / `primaryContainer` / `RingExercise`. Всё остальное — тот же тёмный фон.

| Тема | primary (акцент) | primaryContainer (dim) | Название |
|------|-----------------|----------------------|----------|
| Lime (по умолчанию) | `#B5FF3A` | `#2A3318` | Заряд |
| Electric | `#38BEFF` | `#0A1E2A` | Электро |
| Plasma | `#B448F7` | `#200A2E` | Плазма |
| Solar | `#FF8A20` | `#2A1500` | Солнце |
| Pulse | `#FF3A5E` | `#2A0012` | Пульс |

**Реализация:** добавить `data class AccentTheme(val primary: Color, val dim: Color, val name: String)` в `Theme.kt`. В `SettingsRepository` хранить выбранный индекс (`PREF_ACCENT_THEME`). `ZaryadTheme` принимает `accentTheme: AccentTheme` и пробрасывает в `darkColorScheme(primary=..., primaryContainer=...)`. Остальные 4 токена цвета экрана (`RingStudy`, `RingTeeth`, `SportColor`, `Sad`) не меняются.

### Специальные токены для анимаций

```kotlin
// добавить в Theme.kt
val GlowAlpha = 0.18f      // свечение за полным кольцом
val TrackAlpha = 0.10f     // незаполненная дорожка кольца
val PulseAlpha = 0.06f     // пульс active-таймера
```

---

## 3. Типографика — точечные правки

Текущий `ZaryadTypography` хорош. Добавить два новых стиля:

```kotlin
// в ZaryadTypography
displayTimer = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 72.sp,
    letterSpacing = (-2).sp,
    fontFeatureSettings = "tnum",  // tabular digits — цифры не дрыгаются
)
numberXL = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 48.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum",
)
```

`displayTimer` — для экрана таймера. `numberXL` — для центра кольца на TodayScreen и счётчика стрика.

---

## 4. Маскот «Заряд»

### Концепция

Стилизованный силуэт молнии с лицом. Молния — абстрактная, жирная, читается за 100ms. Лицо: два круга-глаза + дуга рта. Никакого реализма, никаких деталей. Голос персонажа — сама приложение (он тихий, но *присутствует*).

Размер в коде: 80×100dp. Масштабируется в 40×50dp для виджета.

### Форма молнии (Canvas Path)

Молния строится как семиточечный многоугольник (размер 1×1.25 в normalized coords, затем scale до нужного dp):

```kotlin
// ui/components/MascotShape.kt — новый файл
fun Path.buildLightningBolt(w: Float, h: Float) {
    // верхняя стрелка
    moveTo(w * 0.58f, 0f)
    lineTo(w * 0.15f, h * 0.52f)
    lineTo(w * 0.42f, h * 0.48f)
    // нижняя стрелка
    lineTo(w * 0.42f, h * 0.48f)
    lineTo(w * 0.00f, h * 1.0f)
    lineTo(w * 0.85f, h * 0.50f)
    lineTo(w * 0.58f, h * 0.54f)
    close()
}
```

Глаза: два `drawCircle` на Offset(w*0.32f, h*0.28f) и Offset(w*0.58f, h*0.22f), radius = w*0.07f.
Рот: `drawArc` по центру тела.

### Состояния маскота

| Состояние | Условие | Глаза | Рот | Тело | Анимация |
|-----------|---------|-------|-----|------|----------|
| `CHARGED` | стрик ≥ 7 | круглые, широкие | улыбка | цвет акцента, glow-ореол | мелкие искры вокруг, pulse 1.0→1.04 |
| `GOOD` | стрик 1–6 | нормальные | лёгкая улыбка | цвет акцента | нет |
| `IDLE` | стрик 0, день не начат | нормальные | нейтраль | акцент, dim 80% | нет |
| `SLIPPING` | пропущен 1 день | полуприкрытые | нейтраль | серый #6B7280 | еле заметное покачивание |
| `DRAINED` | пропущено 2+ дней | тяжёлые веки | грусть | серый #4B5563 | ZZZ-частицы, покачивание |
| `CELEBRATING` | все кольца = 1.0 | звёздочки (★) | открытый рот | акцент + белый glow | bounce вверх 0→-16dp, rotation ±15° |

### Enum и переход состояний

```kotlin
// domain/Models.kt (добавить)
enum class MascotMood { CHARGED, GOOD, IDLE, SLIPPING, DRAINED, CELEBRATING }

fun mascotMood(streak: Int, allRingsClosed: Boolean, daysMissed: Int): MascotMood = when {
    allRingsClosed -> MascotMood.CELEBRATING
    streak >= 7    -> MascotMood.CHARGED
    streak >= 1    -> MascotMood.GOOD
    daysMissed >= 2 -> MascotMood.DRAINED
    daysMissed == 1 -> MascotMood.SLIPPING
    else           -> MascotMood.IDLE
}
```

### Composable маскота

```kotlin
// ui/components/MascotView.kt — новый файл
@Composable
fun MascotView(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
) {
    val transition = updateTransition(targetState = mood, label = "mascot")

    // Цвет тела
    val bodyColor by transition.animateColor(
        transitionSpec = { tween(400) }, label = "bodyColor"
    ) { m ->
        when (m) {
            MascotMood.CHARGED, MascotMood.CELEBRATING -> Accent
            MascotMood.GOOD                            -> Accent.copy(alpha = 0.9f)
            MascotMood.IDLE                            -> Accent.copy(alpha = 0.6f)
            MascotMood.SLIPPING                        -> Color(0xFF6B7280)
            MascotMood.DRAINED                         -> Color(0xFF4B5563)
        }
    }

    // Пульс (scale) для CHARGED и CELEBRATING
    val pulseScale by transition.animateFloat(
        transitionSpec = {
            infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            )
        }, label = "pulse"
    ) { m ->
        if (m == MascotMood.CHARGED || m == MascotMood.CELEBRATING) 1.04f else 1.0f
    }

    // bounce Y для CELEBRATING
    val bounceY by transition.animateFloat(
        transitionSpec = { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium) },
        label = "bounceY"
    ) { m -> if (m == MascotMood.CELEBRATING) -16f else 0f }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulseScale; scaleY = pulseScale
                translationY = bounceY
            },
        contentAlignment = Alignment.Center,
    ) {
        val w = with(LocalDensity.current) { size.toPx() }
        val h = w * 1.25f
        Canvas(Modifier.size(size, size * 1.25f)) {
            val path = Path().apply { buildLightningBolt(w, h) }
            drawPath(path, bodyColor)
            // glow ореол для CHARGED/CELEBRATING
            if (mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING) {
                drawPath(path, bodyColor.copy(alpha = 0.25f),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            // Глаза
            val eyeR = w * 0.07f
            val eyeColor = if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING)
                Color(0xFF9AA4B2) else Color(0xFF0B0E13)
            drawCircle(eyeColor, eyeR, Offset(w * 0.32f, h * 0.35f))
            drawCircle(eyeColor, eyeR, Offset(w * 0.58f, h * 0.29f))
            // Веки (SLIPPING/DRAINED)
            if (mood == MascotMood.SLIPPING || mood == MascotMood.DRAINED) {
                val lidAlpha = if (mood == MascotMood.DRAINED) 0.7f else 0.4f
                drawRect(
                    bodyColor.copy(alpha = lidAlpha),
                    topLeft = Offset(w * 0.25f, h * 0.28f),
                    size = Size(w * 0.15f, eyeR * lidAlpha * 1.5f),
                )
            }
        }
        // ZZZ-частицы для DRAINED (отдельный Composable)
        if (mood == MascotMood.DRAINED) ZzzParticles(size)
    }
}

@Composable
private fun ZzzParticles(parentSize: Dp) {
    // Три «Z» всплывают вверх и исчезают с разными задержками
    val offsets = listOf(0, 300, 600)
    offsets.forEach { delay ->
        val anim = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            delay(delay.toLong())
            anim.animateTo(1f, tween(1200, easing = LinearEasing))
            // Бесконечный цикл
            while (true) {
                anim.snapTo(0f)
                kotlinx.coroutines.delay(600)
                anim.animateTo(1f, tween(1200))
            }
        }
        val alpha = 1f - anim.value
        val yOffset = anim.value * -24f
        Text(
            "Z",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary.copy(alpha = alpha),
            modifier = Modifier
                .offset(x = (parentSize * 0.65f), y = (parentSize * 0.1f))
                .graphicsLayer { translationY = yOffset },
        )
    }
}
```

---

## 5. Система движения — опорная точка: кольцо

Анимация плавного заполнения кольца, которая *зашла* пользователю — это `tween(900)` в текущем `ActivityRings`. Разбираем, почему она работает, и строим на этом всю систему.

**Почему работает:**
- 900ms — достаточно долго, чтобы глаз *увидел* прогресс, но не скучал.
- `StrokeCap.Round` даёт ощущение плавности на торцах.
- Arc рисуется с `-90f` (12 часов) — интуитивно.

**Что добавим:**
1. Заменить `tween` на `spring` — ощущение упругости в конечной точке.
2. Добавить эффект двухфазного заполнения: «рывок» к 0.5 → пауза → «рывок» к 1.0 (только при первом достижении каждого порога).
3. Добавить glow-дорожку под торцом дуги.

---

## 6. Таблица спецификаций анимаций

| Элемент | Тип spec | dampingRatio | stiffness | duration | easing |
|---------|----------|--------------|-----------|----------|--------|
| Заполнение кольца (обычное) | `spring` | `MediumBouncy` | `StiffnessLow` | — | — |
| Кольцо достигло 0.5 (реакция) | `spring` | `HighBouncy` | `StiffnessMedium` | — | — |
| Кольцо достигло 1.0 (реакция) | `spring` | `LowBouncy` | `StiffnessVeryLow` | — | — |
| HabitButton: scale при тапе | `spring` | `HighBouncy` | `StiffnessMedium` | — | — |
| Checkmark draw-in | `tween` | — | — | 200ms | `FastOutSlowIn` |
| List item entrance (slide+fade) | `tween` | — | — | 280ms | `EaseOutCubic` |
| Stagger delay между items | offset | — | — | 60ms × index | — |
| Tab switch (fade) | `tween` | — | — | 220ms | `LinearEasing` |
| Number count-up | `tween` | — | — | 600ms | `FastOutSlowIn` |
| Streak chip pop | `spring` | `MediumBouncy` | `StiffnessMedium` | — | — |
| Маскот pulse | `infiniteRepeatable(tween 1200)` | — | — | 1200ms | `FastOutSlowIn` |
| Маскот bounce (celebration) | `spring` | `MediumBouncy` | `StiffnessMedium` | — | — |
| Confetti burst | Konfetti (particle system) | — | — | 100ms emit | — |
| Timer ring pulse (running) | `infiniteRepeatable(tween 2000)` | — | — | 2000ms | `SineEasing` |
| Screen enter (bottom nav) | `AnimatedContent slideIn` | — | — | 300ms | `EaseOutCubic` |

---

## 7. Кольца прогресса — детальная спецификация

### 7.1 Замена tween → spring в ActivityRings

Файл: `ui/components/Charts.kt`

```kotlin
// БЫЛО:
val a by animateFloatAsState(
    targetValue = rings[i].progress.coerceIn(0f, 1f),
    animationSpec = tween(900),
    label = "ring$i",
)

// СТАЛО:
val a by animateFloatAsState(
    targetValue = rings[i].progress.coerceIn(0f, 1f),
    animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,  // 0.5f
        stiffness = Spring.StiffnessLow,                  // 200f
    ),
    label = "ring$i",
)
```

### 7.2 Двухфазное заполнение (milestone-реакция)

Для кольца, которое проходит через 0.5f (половина) и 1.0f (закрытие), нужен отдельный `Animatable` с последовательными вызовами. Это делается в компоненте `ActivityRings` через `LaunchedEffect`.

```kotlin
// В ActivityRings заменить animateFloatAsState на Animatable + LaunchedEffect:
@Composable
fun ActivityRings(
    rings: List<RingSpec>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 16.dp,
    gap: Dp = 6.dp,
    trackColor: Color = Color.White.copy(alpha = TrackAlpha),
    onRingMilestone: ((ringIndex: Int, milestone: Float) -> Unit)? = null,
) {
    val animatables = remember(rings.size) {
        List(rings.size) { Animatable(0f) }
    }

    rings.forEachIndexed { i, spec ->
        val target = spec.progress.coerceIn(0f, 1f)
        val prev = remember { mutableFloatStateOf(animatables[i].value) }

        LaunchedEffect(target) {
            val from = animatables[i].value
            val midpoint = 0.5f

            // Пересекаем 0.5 снизу — двухфазный рывок
            if (from < midpoint && target >= midpoint) {
                animatables[i].animateTo(
                    midpoint,
                    spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium),
                )
                onRingMilestone?.invoke(i, 0.5f)
                kotlinx.coroutines.delay(80)  // микропауза — ощущение «щелчка»
                animatables[i].animateTo(
                    target,
                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                )
            } else {
                animatables[i].animateTo(
                    target,
                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                )
            }

            // Событие закрытия
            if (target >= 1.0f && prev.floatValue < 1.0f) {
                onRingMilestone?.invoke(i, 1.0f)
            }
            prev.floatValue = target
        }
    }

    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val gapPx = gap.toPx()
        rings.forEachIndexed { index, ring ->
            val inset = stroke / 2f + index * (stroke + gapPx)
            val diameter = size.minDimension - inset * 2f
            if (diameter <= 0f) return@forEachIndexed
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val progress = animatables[index].value

            // Дорожка
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))

            if (progress > 0f) {
                val sweepAngle = 360f * progress.coerceIn(0f, 1f)
                drawArc(ring.color, -90f, sweepAngle, false, topLeft, arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round))

                // Glow на торце дуги (для полностью закрытых колец)
                if (progress >= 1.0f) {
                    drawArc(ring.color.copy(alpha = GlowAlpha), -90f, 360f, false,
                        topLeft, arcSize,
                        style = Stroke(stroke + 6.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}
```

### 7.3 Подписка на milestone в TodayScreen

```kotlin
// ui/screens/TodayScreen.kt
val haptic = LocalHapticFeedback.current
val view = LocalView.current
var allRingsClosed by remember { mutableStateOf(false) }

ActivityRings(
    rings = listOf(...),
    onRingMilestone = { ringIndex, milestone ->
        when (milestone) {
            0.5f -> view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            1.0f -> {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)  // API 30+
                // На API 26–29 CONFIRM нет, fallback:
                if (Build.VERSION.SDK_INT < 30) {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                // Проверяем, все ли кольца закрыты
                val ex = day.exerciseCount == 2
                val teeth = day.teethCount == 2
                val study = studySec.toFloat() / goalSec >= 1f
                if (ex && teeth && study) allRingsClosed = true
            }
        }
    }
)

// Celebration overlay
if (allRingsClosed) {
    DayCompleteCelebration(onDismiss = { allRingsClosed = false })
}
```

---

## 8. HabitButton — анимация тапа

### 8.1 Scale-pop при переключении

```kotlin
// ui/components/Common.kt — обновить HabitButton
@Composable
fun HabitButton(
    label: String,
    checked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    // Scale: при нажатии «схлопывается» до 0.94, потом пружинит обратно
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium),
        label = "habitScale",
    )

    // Цвета — анимированный переход
    val bg by animateColorAsState(
        targetValue = if (checked) accent.copy(alpha = 0.16f)
                      else MaterialTheme.colorScheme.surface,
        animationSpec = tween(200),
        label = "habitBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) accent else MaterialTheme.colorScheme.outline,
        animationSpec = tween(200),
        label = "habitBorder",
    )
    val fg by animateColorAsState(
        targetValue = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "habitFg",
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(
                if (!checked) HapticFeedbackType.LongPress
                else HapticFeedbackType.TextHandleMove
            )
            onClick()
        },
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        interactionSource = remember { MutableInteractionSource() }.also { source ->
            LaunchedEffect(source) {
                source.interactions.collect { interaction ->
                    pressed = interaction is PressInteraction.Press
                }
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            // Checkmark draw-in: animated clip path
            AnimatedCheckmark(checked = checked, accent = accent, fg = fg)
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

@Composable
private fun AnimatedCheckmark(checked: Boolean, accent: Color, fg: Color) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "check",
    )
    val bgColor by animateColorAsState(
        targetValue = if (checked) accent else Color.Transparent,
        animationSpec = tween(150),
        label = "checkBg",
    )
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                if (checked) BorderStroke(0.dp, Color.Transparent)
                else BorderStroke(1.5.dp, fg),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (progress > 0f) {
            Canvas(Modifier.size(12.dp)) {
                // Рисуем «галочку» с прогрессом [0,1]
                val path = Path()
                val w = size.width; val h = size.height
                path.moveTo(w * 0.1f, h * 0.5f)
                path.lineTo(w * 0.4f, h * 0.8f)
                path.lineTo(w * 0.9f, h * 0.2f)
                drawPath(
                    path = path,
                    color = Color(0xFF0B0E13),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(progress * 100f, 100f), 0f
                        ),
                    ),
                )
            }
        }
    }
}
```

---

## 9. Entrance анимация списков (stagger)

Используется при открытии экрана. Каждый элемент списка появляется с задержкой `index × 60ms`.

### Паттерн: AnimatedItem + stagger через LaunchedEffect

```kotlin
// ui/components/Common.kt — добавить
@Composable
fun StaggeredItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = tween(280, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(280)),
        modifier = modifier,
    ) {
        content()
    }
}
```

Использование в TodayScreen (секции Зарядка/Зубы/Спорт):

```kotlin
// Каждую секцию оборачивать:
StaggeredItem(index = 0) { SectionTitle("Зарядка") }
StaggeredItem(index = 1) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HabitButton("Утром", day.exMorning, RingExercise, vm::toggleExerciseMorning, Modifier.weight(1f))
        HabitButton("Вечером", day.exEvening, RingExercise, vm::toggleExerciseEvening, Modifier.weight(1f))
    }
}
StaggeredItem(index = 2) { SectionTitle("Зубы") }
// ...
```

---

## 10. Переходы между экранами (табы)

Текущий код: простой `when(tabIndex)` без анимации в `ZaryadNav.kt`.

**Замена:** `AnimatedContent` с направленным слайдом.

```kotlin
// ui/ZaryadNav.kt — внутри ZaryadRoot
val tabs = listOf("Сегодня", "Учёба", "Календарь", "Статистика")
var tabIndex by rememberSaveable { mutableIntStateOf(0) }

AnimatedContent(
    targetState = tabIndex,
    transitionSpec = {
        val direction = if (targetState > initialState) 1 else -1
        (slideInHorizontally(
            initialOffsetX = { it * direction / 4 },  // не весь экран, мягче
            animationSpec = tween(300, easing = FastOutSlowInEasing),
        ) + fadeIn(tween(300))) togetherWith
        (slideOutHorizontally(
            targetOffsetX = { -it * direction / 4 },
            animationSpec = tween(300, easing = FastOutSlowInEasing),
        ) + fadeOut(tween(150)))
    },
    label = "tabContent",
) { tab ->
    when (tab) {
        0 -> TodayScreen(vm, ...)
        1 -> StudyScreen(vm, ...)
        2 -> CalendarScreen(vm, ...)
        3 -> StatsScreen(vm, ...)
    }
}
```

**Почему 1/4 ширины, а не полная:** полный слайд мелькает агрессивно. Четверть ширины даёт ощущение глубины без головокружения — паттерн из Material3 guidelines для bottom nav.

---

## 11. Count-up числовых значений

Используется для: стрика в StreakChip, центрального числа в кольце (`exCount/2`), счётчика минут.

```kotlin
// ui/components/Common.kt — добавить
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "counter",
    )
    Text(text = "$animated", style = style, color = color, modifier = modifier)
}
```

Для чисел в центре кольца (`$exCount/2`) в `TodayScreen`:

```kotlin
// БЫЛО:
Text("$exCount/2", fontSize = 40.sp, ...)

// СТАЛО:
Row(verticalAlignment = Alignment.CenterVertically) {
    AnimatedCounter(value = exCount, style = MaterialTheme.typography.numberXL)
    Text("/2", style = MaterialTheme.typography.titleLarge,
         color = MaterialTheme.colorScheme.onSurfaceVariant)
}
```

---

## 12. Празднование «День закрыт» (все кольца = 1.0)

### 12.1 Зависимость — Konfetti

Добавить в `gradle/libs.versions.toml`:

```toml
[versions]
konfetti = "2.0.5"

[libraries]
konfetti-compose = { group = "nl.dionsegijn", name = "konfetti-compose", version.ref = "konfetti" }
```

В `app/build.gradle.kts`:

```kotlin
implementation(libs.konfetti.compose)
```

Konfetti 2.0.5: minSdk 16, Compose-first API (`KonfettiView`), ~50 KB, нет тяжёлых транзитивных зависимостей.

### 12.2 Composable «День закрыт»

```kotlin
// ui/components/DayCompleteCelebration.kt — новый файл
@Composable
fun DayCompleteCelebration(
    accentColor: Color = Accent,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current

    // Запускаем хаптик при появлении
    LaunchedEffect(Unit) {
        // Двойной пульс: подтверждение + торжество
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        delay(200)
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    val confettiState = rememberKonfettiState()
    LaunchedEffect(Unit) {
        confettiState.setParty(
            Party(
                speed = 0f,
                maxSpeed = 35f,
                damping = 0.9f,
                angle = Angle.BOTTOM,  // взрыв вверх
                spread = Spread.ROUND,
                colors = listOf(
                    accentColor.toArgb(),
                    RingStudy.toArgb(),
                    RingTeeth.toArgb(),
                    SportColor.toArgb(),
                    0xFFFFFFFF.toInt(),
                ),
                emitter = Emitter(duration = 120, TimeUnit.MILLISECONDS).max(100),
                position = Position.Relative(0.5, 0.6),
            )
        )
    }

    // Оверлей
    Box(Modifier.fillMaxSize()) {
        KonfettiView(
            modifier = Modifier.fillMaxSize(),
            parties = confettiState.party,
        )
        // Центральная карточка с маскотом
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(100); visible = true }

        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                  + fadeIn(tween(200)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = SurfaceColor,
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .clickable { onDismiss() },
            ) {
                Column(
                    Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MascotView(mood = MascotMood.CELEBRATING, size = 96.dp)
                    Text(
                        "День закрыт!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = accentColor,
                    )
                    Text(
                        "Все кольца заполнены. Так держать.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    // Автозакрытие через 4 секунды
    LaunchedEffect(Unit) {
        delay(4000)
        onDismiss()
    }
}
```

---

## 13. Карта тактильной обратной связи

Все вызовы хаптика идут через один из двух путей:
- `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.*)` — высокоуровневый, работает везде
- `LocalView.current.performHapticFeedback(HapticFeedbackConstants.*)` — больше типов, тоже без `VIBRATE` пермишна, fallback встроен в систему

| Действие | API | Константа | Ощущение |
|----------|-----|-----------|----------|
| Привычка: отметить ✓ | `LocalHapticFeedback` | `LongPress` | тяжёлый щелчок |
| Привычка: снять отметку | `LocalHapticFeedback` | `TextHandleMove` | лёгкое касание |
| Кольцо достигло 0.5 | `LocalView` | `HapticFeedbackConstants.CLOCK_TICK` | тихий тик |
| Кольцо достигло 1.0 | `LocalView` | `CONFIRM` (API 30+) / `VIRTUAL_KEY` (26–29) | чёткий удар |
| Все кольца закрыты | `LocalView` × 2 с delay(200) | `CONFIRM` + `CONFIRM` | двойной удар |
| Таймер: Старт | `LocalView` | `VIRTUAL_KEY` | стандартный клик |
| Таймер: Стоп | `LocalHapticFeedback` | `LongPress` | тяжёлый — финал |
| Навигация по табам | нет | — | tab-переходы хаптик не нужен |
| Кнопка настроек | `LocalHapticFeedback` | `TextHandleMove` | лёгкое |

```kotlin
// Утилита для безопасного вызова CONFIRM с fallback:
fun View.hapticConfirm() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
```

---

## 14. Экран таймера / фокуса — визуальный редизайн

### Проблема v1

Тап по предмету мгновенно запускает таймер. Нет явного Start/Stop. Нет ощущения «режима фокуса».

### Концепция v2

Экран делится на два режима через `AnimatedContent`:

**Режим выбора (timer.running == false):**
- Список предметов — крупные карточки (не chips) с цветной левой полосой и иконкой
- Под каждым — время за сегодня
- Кнопка «Старт» появляется только после выбора предмета

**Режим фокуса (timer.running == true):**
- Фон экрана окрашивается в `subjectColor.copy(alpha = 0.06f)` — атмосфера
- Большое кольцо (240dp) по центру: заполнение = elapsed / дневная цель учёбы
- Внутри кольца — таймер `HH:MM:SS` шрифтом `displayTimer` (72sp bold tabular)
- Под таймером — название предмета
- Кнопки внизу: **Пауза** (secondary) | **Стоп** (tertiary / destructive)
- Анимация: кольцо слегка пульсирует (scale 1.0↔1.01, period 2s)

### Код — режим фокуса

```kotlin
// ui/screens/StudyScreen.kt — заменить таймерный блок
@Composable
private fun FocusMode(
    timer: TimerUi,
    now: Long,
    goalSec: Int,
    onPause: () -> Unit,
    onStop: () -> Unit,
) {
    val elapsed = ((now - timer.startMillis) / 1000).coerceAtLeast(0)
    val progress = (elapsed.toFloat() / goalSec.coerceAtLeast(1)).coerceIn(0f, 1f)
    val subjectColor = Color(timer.color)

    // Пульс кольца
    val infiniteTransition = rememberInfiniteTransition(label = "timerPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.012f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .background(subjectColor.copy(alpha = 0.06f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Большое фокус-кольцо
            Box(
                Modifier
                    .size(240.dp)
                    .graphicsLayer { scaleX = pulseScale; scaleY = pulseScale },
                contentAlignment = Alignment.Center,
            ) {
                ActivityRings(
                    rings = listOf(RingSpec(progress, subjectColor)),
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 18.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatStopwatch(elapsed),
                        style = ZaryadTypography.displayTimer,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        timer.subjectName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subjectColor,
                    )
                }
            }

            // Кнопки управления
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Пауза — placeholder (в v2 добавить pause state в VM)
                OutlinedButton(
                    onClick = onPause,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.5.dp, subjectColor.copy(alpha = 0.6f)),
                ) {
                    Text("Пауза", color = subjectColor)
                }
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Sad,
                        contentColor = MaterialTheme.colorScheme.background,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Стоп", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
```

### Код — режим выбора (до старта)

```kotlin
@Composable
private fun SubjectSelector(
    subjects: List<SubjectEntity>,
    onStart: (SubjectEntity) -> Unit,
    onAddSubject: () -> Unit,
) {
    var selected by remember { mutableStateOf<SubjectEntity?>(null) }
    val view = LocalView.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        subjects.forEachIndexed { i, s ->
            val isSelected = selected?.id == s.id
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) Color(s.color) else MaterialTheme.colorScheme.outline,
                animationSpec = tween(200), label = "subjectBorder$i",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) Color(s.color).copy(alpha = 0.12f)
                              else MaterialTheme.colorScheme.surface,
                animationSpec = tween(200), label = "subjectBg$i",
            )
            StaggeredItem(index = i) {
                Surface(
                    onClick = {
                        selected = if (isSelected) null else s
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, borderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier
                                .size(4.dp, 32.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(s.color))
                        )
                        Text(
                            s.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Кнопка Старт — появляется при выборе
        AnimatedVisibility(
            visible = selected != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val s = selected ?: return@AnimatedVisibility
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onStart(s)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(s.color),
                    contentColor = Color(0xFF0B0E13),
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(
                    "Старт — ${s.name}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}
```

---

## 15. Виджет v2 — визуальный дизайн

### Текущий виджет

Текстовый список в `DayWidget.kt`. Кнопка-одна-на-весь-виджет.

### v2 — целевой вид

Glance 1.1.1 ограничен: нет Canvas, нет кастомных Composable с graphicsLayer. Но можно сделать значительно лучше текущего.

**Размер 4×2 (основной):**
```
┌─────────────────────────────────────────┐
│  ⚡ Заряд          🔥 14 дней            │
│                                          │
│  ████░░ Зарядка   2/2 ✓                 │
│  ██░░░░ Учёба     34 мин                │
│  █████░ Зубы      2/2 ✓                 │
│                                          │
│  [ + Зарядка утром ]                     │
└─────────────────────────────────────────┘
```

**Прогресс-бары** реализуются через `Box` с `fillMaxWidth(fraction)` + `cornerRadius`:

```kotlin
// widget/DayWidget.kt — добавить
@Composable
private fun MiniProgressBar(
    progress: Float,
    color: Color,
    modifier: GlanceModifier = GlanceModifier,
) {
    Box(
        modifier = modifier
            .height(6.dp)
            .background(ColorProvider(Color(0xFF2C3440)))
            .cornerRadius(3.dp)
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))  // Glance поддерживает fraction
                .background(ColorProvider(color))
                .cornerRadius(3.dp),
        )
    }
}
```

**Маскот в виджете** — упрощённый emoji-вариант (Glance не поддерживает Canvas). В шапке:
```kotlin
Text(
    text = when (mood) {
        MascotMood.CELEBRATING, MascotMood.CHARGED -> "⚡"
        MascotMood.SLIPPING -> "😶"
        MascotMood.DRAINED -> "😔"
        else -> "⚡"
    },
    style = TextStyle(fontSize = 18.sp),
)
```

Полноценный маскот (Canvas) — только в основном приложении. Это ограничение Glance, не архитектурное.

---

## 16. Empty States с маскотом

### Первый запуск / пустой день

```kotlin
// ui/components/MascotView.kt — добавить
@Composable
fun EmptyStateMascot(
    title: String,
    subtitle: String,
    mood: MascotMood = MascotMood.IDLE,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MascotView(mood = mood, size = 72.dp)
        Text(title, style = MaterialTheme.typography.titleMedium,
             color = MaterialTheme.colorScheme.onBackground)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium,
             color = MaterialTheme.colorScheme.onSurfaceVariant,
             textAlign = TextAlign.Center)
    }
}
```

Применения:
- `StatsScreen` без данных → `EmptyStateMascot("Пока нет данных", "Начни отмечать привычки", MascotMood.IDLE)`
- `StudyScreen` без предметов → `EmptyStateMascot("Добавь предмет", "Нажми + чтобы начать", MascotMood.IDLE)`
- Пропущено 2+ дня → маскот в `DRAINED` в шапке TodayScreen

---

## 17. StreakChip — оживление

```kotlin
// ui/screens/TodayScreen.kt — обновить StreakChip
@Composable
private fun StreakChip(streak: Int, mood: MascotMood) {
    val scale by animateFloatAsState(
        targetValue = if (mood == MascotMood.CELEBRATING || mood == MascotMood.CHARGED) 1.05f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "streakScale",
    )
    val textColor by animateColorAsState(
        targetValue = when (mood) {
            MascotMood.CELEBRATING, MascotMood.CHARGED -> Accent
            MascotMood.SLIPPING, MascotMood.DRAINED -> Sad
            else -> MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(400),
        label = "streakColor",
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING) "💤" else "🔥",
                 fontSize = 16.sp)
            AnimatedCounter(value = streak, style = MaterialTheme.typography.titleMedium,
                           color = textColor)
        }
    }
}
```

---

## 18. Производительность и ограничения

### graphicsLayer vs модификаторы Modifier

Для анимаций scale/alpha/translation использовать `graphicsLayer { }`, а не `Modifier.scale()` или `Modifier.alpha()`. `graphicsLayer` исполняется на RenderThread без recomposition — критично для ring pulse и mascot pulse, которые идут постоянно.

```kotlin
// ПРАВИЛЬНО (нет recomposition на каждый кадр):
Modifier.graphicsLayer { scaleX = scale; scaleY = scale }

// НЕПРАВИЛЬНО (вызывает recomposition):
Modifier.scale(scale)
```

### Canvas в ActivityRings

Текущий код уже использует `Canvas` — это верно. Единственное добавление — glow эффект рисуется двойным `drawArc` с большим stroke и меньшей alpha. Не требует BlurMaskFilter (нет в Compose Canvas API без experimental), визуально достаточно.

### Konfetti

`KonfettiView(Modifier.fillMaxSize())` должен быть в `Box` поверх всего контента, не внутри `Column`. Он не блокирует touches (particles не interactable). Минимальное влияние на производительность — 100 частиц за 120ms, затем система останавливается сама.

### animateIntAsState для count-up

При большом числе (например, count-up с 0 до 1200 секунд) `animateIntAsState` с `tween(600)` даст плавный счётчик. Не нужно самому делать цикл — Compose вычисляет lerp за вас.

---

## 19. Чеклист внедрения (порядок минимального риска)

1. **Theme.kt** — добавить AccentTheme, GlowAlpha/TrackAlpha/PulseAlpha, displayTimer/numberXL стили. Нет рисков.
2. **Charts.kt (ActivityRings)** — заменить tween→spring, добавить Animatable + LaunchedEffect, onRingMilestone callback. Тест: запустить TodayScreen, убедиться что кольца плавно анимируются.
3. **Common.kt (HabitButton)** — добавить scale-pop, animateColorAsState, AnimatedCheckmark, haptic. Тест: тапы по кнопкам.
4. **Common.kt** — добавить StaggeredItem, AnimatedCounter. Обернуть секции TodayScreen.
5. **ZaryadNav.kt** — добавить AnimatedContent для переходов. Тест: переключение табов.
6. **StudyScreen.kt** — SubjectSelector + FocusMode composables, перевести на явный Start/Stop.
7. **MascotView.kt** — новый файл, MascotShape, MascotMood enum, MascotView composable.
8. **DayCompleteCelebration.kt** — новый файл. Добавить Konfetti в libs.versions.toml.
9. **DayWidget.kt** — добавить MiniProgressBar, обновить layout под v2.
10. **TodayScreen.kt** — подключить маскот, StreakChip с mood, celebration trigger.

---

*Документ составлен: 2026-06-18. Привязан к Compose BOM 2025.10.01 (Compose 1.9.x), minSdk 26, Konfetti 2.0.5.*
