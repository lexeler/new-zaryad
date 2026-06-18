# Богатый виджет «Заряд» — исследование и дизайн

**Дата:** 2026-06-18
**Цель:** Заменить слабый v1-виджет на виджет уровня Duolingo: маскот с настроением, крупный стрик, кольца прогресса, быстрые действия, три размера.

---

## 1. Что умеет Glance 1.1.1

### Доступные элементы

| Возможность | Статус | Примечание |
|---|---|---|
| `Box`, `Column`, `Row` | Да | Транслируются в `RelativeLayout`/`LinearLayout` |
| `Image` + `ImageProvider(resId)` | Да | Ресурс drawable напрямую |
| `Image` + `ImageProvider(bitmap)` | **Да** | Ключевой приём для колец и маскота |
| `Image` + `ImageProvider(uri)` | Да | Для `content://` URI |
| `Text` с `TextStyle` | Да | `fontWeight`, `fontSize`, `color`; только системные шрифты |
| `Button` с `ButtonColors` | Да (1.1.0+) | Заливка и обводка |
| `LinearProgressIndicator` | Да | Детерминированный прогресс (0–1), только линейный |
| `CircularProgressIndicator` | Да | **Только indeterminate** (спиннер); дуговой прогресс — только через bitmap |
| `cornerRadius` modifier | Да | `GlanceModifier.cornerRadius(12.dp)` |
| `background` с ColorProvider | Да | Одноцветный фон |
| `background` с drawable | Да | XML shape drawable → закруглённый фон с градиентом |
| `SizeMode.Responsive` | **Да** | Несколько фиксированных размеров + `LocalSize.current` |
| `clickable(actionRunCallback<T>())` | **Да** | Быстрые действия без открытия приложения |
| `clickable(actionStartActivity<T>())` | Да | Открыть Activity |
| `GlanceTheme` + `ColorProviders` | Да (1.1.0+) | Кастомная цветовая схема |
| `Scaffold` + `TitleBar` | Да (1.1.0+) | Структурированный layout |
| `LazyColumn` | Да | Транслируется в `ListView`; для коротких списков |
| `Switch`, `CheckBox` | Да (Android 12+) | Compound buttons |
| Ripple при нажатии | Да (1.1.0+) | Автоматически при `clickable` |

### Чего Glance НЕ умеет (RemoteViews-ограничения)

| Ограничение | Последствие / Обходной путь |
|---|---|
| Нет `Canvas` composable | Кольца, дуги, маскот → рендер в `android.graphics.Bitmap` заранее |
| Нет анимаций (`animateFloatAsState`) | Виджет статичен; «анимация» — смена bitmap при обновлении |
| Нет `Brush`/градиентных заливок напрямую | XML drawable с `gradient` → `GlanceModifier.background(ImageProvider(R.drawable.xxx))` |
| Только системные шрифты | Нельзя использовать встроенный Inter/Nunito |
| Ограничение памяти RemoteViews ≈8 МБ | Суммарный объём всех bitmap в одном виджете; 3–4 кольца + маскот ≈ 1 МБ — безопасно |
| Нет `Modifier.clip` или `Canvas.clipPath` | Округление через drawable XML или `cornerRadius` modifier |
| Нет `MaterialTheme` Compose | Использовать `GlanceTheme.colors` |
| Нет `remember` / `derivedStateOf` | Нет; данные передаются через параметры composable |

**Вывод:** Для любого нестандартного рисунка (кольца прогресса, маскот-молния) — единственный путь — рендер через `android.graphics.Canvas` в `Bitmap` и передача в `ImageProvider(bitmap)`.

---

## 2. Техника рендеринга через Bitmap + Canvas

### Принцип

`provideGlance` — suspend-функция. До вызова `provideContent { }` создаём нужные bitmap на `Dispatchers.Default`, передаём в composable через замыкание.

```kotlin
override suspend fun provideGlance(context: Context, id: GlanceId) {
    Graph.init(context)
    // ... загрузка данных из repo (suspend, IO-bound — ок) ...

    // Рендер bitmap (CPU-bound)
    val density = context.resources.displayMetrics.density
    val ringBmp = withContext(Dispatchers.Default) {
        renderRingsBitmap(
            exProgress    = exCount / 2f,
            studyProgress = (studyMin / 45f).coerceIn(0f, 1f),
            teethProgress = teethCount / 2f,
            sizePx        = (112 * density).toInt(),
        )
    }
    val mascotBmp = withContext(Dispatchers.Default) {
        renderMascotBitmap(mood = mood, sizePx = (72 * density).toInt())
    }

    provideContent {
        WidgetContent(
            ringsProvider  = ImageProvider(ringBmp),
            mascotProvider = ImageProvider(mascotBmp),
            // ... остальные данные
        )
    }
}
```

Размер bitmap для 3 колец при `density=2.0`: 112×2 = 224px → 224×224×4 = ~195 КБ.
Маскот 72dp × 2.0 = 144px → ~81 КБ. Итого ≈ 280 КБ из лимита 8 МБ — абсолютно безопасно.

### Рендер колец прогресса

```kotlin
// widget/WidgetBitmaps.kt (новый файл)
package com.lexeler.zaryad.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

private val RING_COLORS = intArrayOf(
    0xFFB5FF3A.toInt(), // зарядка (neon green)
    0xFF36D6E7.toInt(), // учёба (cyan)
    0xFFFF4D8D.toInt(), // зубы (pink)
)
private const val TRACK_ALPHA = 0x1A // 10% белого

fun renderRingsBitmap(
    exProgress: Float,
    studyProgress: Float,
    teethProgress: Float,
    sizePx: Int,
): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val strokePx = sizePx * 0.115f  // ~13dp при 112dp
    val gapPx    = sizePx * 0.044f  // ~5dp при 112dp

    val progressValues = floatArrayOf(exProgress, studyProgress, teethProgress)

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style      = Paint.Style.STROKE
        strokeWidth = strokePx
        strokeCap  = Paint.Cap.ROUND
        color      = (TRACK_ALPHA shl 24) or 0x00FFFFFF
    }

    progressValues.forEachIndexed { i, progress ->
        val inset    = strokePx / 2f + i * (strokePx + gapPx)
        val diameter = sizePx - inset * 2f
        if (diameter <= 0f) return@forEachIndexed
        val rect = RectF(inset, inset, inset + diameter, inset + diameter)

        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        if (progress > 0f) {
            val fillPaint = Paint(trackPaint).apply { color = RING_COLORS[i] }
            canvas.drawArc(rect, -90f, 360f * progress.coerceIn(0f, 1f), false, fillPaint)
        }
    }
    return bmp
}
```

### Рендер маскота-молнии

Молния рисуется как 7-точечный `Path`, поверх — глаза и рот. Три состояния настроения:

```kotlin
// widget/WidgetBitmaps.kt (продолжение)
import android.graphics.Path

enum class MascotMood { CHARGED, DRAINING, DRAINED }

private val MOOD_BODY_COLORS = mapOf(
    MascotMood.CHARGED  to 0xFFB5FF3A.toInt(), // нeon green — заряжен
    MascotMood.DRAINING to 0xFFFFB23E.toInt(), // оранжевый — теряет заряд
    MascotMood.DRAINED  to 0xFFFF5A5F.toInt(), // красный — разряжен
)

fun renderMascotBitmap(mood: MascotMood, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val s = sizePx.toFloat()

    // Тело-молния (7 точек, пропорции как ic_today.xml но масштабированы)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = MOOD_BODY_COLORS.getValue(mood)
    }
    val body = Path().apply {
        moveTo(s * 0.54f, s * 0.04f)
        lineTo(s * 0.21f, s * 0.54f)
        lineTo(s * 0.47f, s * 0.54f)
        lineTo(s * 0.36f, s * 0.96f)
        lineTo(s * 0.79f, s * 0.44f)
        lineTo(s * 0.53f, s * 0.44f)
        lineTo(s * 0.72f, s * 0.04f)
        close()
    }
    canvas.drawPath(body, bodyPaint)

    // Глаза
    val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF151A21.toInt()
    }
    val eyeR = s * 0.075f
    canvas.drawCircle(s * 0.44f, s * 0.27f, eyeR, eyePaint)
    canvas.drawCircle(s * 0.60f, s * 0.24f, eyeR, eyePaint)

    // Бровь (только DRAINED — хмурая)
    if (mood == MascotMood.DRAINED) {
        val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style      = Paint.Style.STROKE
            strokeWidth = s * 0.045f
            strokeCap  = Paint.Cap.ROUND
            color      = 0xFF151A21.toInt()
        }
        canvas.drawLine(s * 0.38f, s * 0.19f, s * 0.50f, s * 0.22f, browPaint)
        canvas.drawLine(s * 0.54f, s * 0.17f, s * 0.67f, s * 0.20f, browPaint)
    }

    // Рот
    val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style      = Paint.Style.STROKE
        strokeWidth = s * 0.045f
        strokeCap  = Paint.Cap.ROUND
        color      = 0xFF151A21.toInt()
    }
    val mouthRect = RectF(s * 0.41f, s * 0.30f, s * 0.63f, s * 0.44f)
    when (mood) {
        MascotMood.CHARGED  -> canvas.drawArc(mouthRect,   0f,  180f, false, mouthPaint) // улыбка
        MascotMood.DRAINING -> canvas.drawLine(s*0.43f, s*0.39f, s*0.61f, s*0.39f, mouthPaint) // прямой рот
        MascotMood.DRAINED  -> canvas.drawArc(mouthRect, 180f,  180f, false, mouthPaint) // грустный
    }

    return bmp
}
```

Функция `determineMood()` для согласованного использования:

```kotlin
fun determineMood(exCount: Int, studyMin: Int, teethCount: Int, streak: Int): MascotMood {
    val anyDone = exCount > 0 || studyMin > 0 || teethCount > 0
    return when {
        anyDone && exCount == 2 && streak > 0 -> MascotMood.CHARGED
        anyDone                               -> MascotMood.DRAINING
        else                                  -> MascotMood.DRAINED
    }
}
```

---

## 3. Три размера виджета (SizeMode.Responsive)

### Конфигурация размеров

```kotlin
// widget/DayWidget.kt
override val sizeMode = SizeMode.Responsive(
    setOf(
        DpSize(140.dp, 110.dp),  // S: 2×2
        DpSize(270.dp, 110.dp),  // M: 4×2
        DpSize(270.dp, 240.dp),  // L: 4×4
    )
)
```

Диспетчеризация в composable через `LocalSize.current`:

```kotlin
@Composable
private fun WidgetContent(/* params */) {
    val size = LocalSize.current
    GlanceTheme(colors = ZaryadWidgetColors) {
        when {
            size.height >= 200.dp -> LargeLayout(/* ... */)
            size.width  >= 250.dp -> MediumLayout(/* ... */)
            else                  -> SmallLayout(/* ... */)
        }
    }
}
```

### Изменения в `day_widget_info.xml`

Текущий файл уже корректен (`maxResizeHeight="300dp"` перекрывает L-размер). Единственное рекомендуемое добавление — `previewLayout`:

```xml
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="140dp"
    android:minHeight="110dp"
    android:targetCellWidth="2"
    android:targetCellHeight="2"
    android:minResizeWidth="110dp"
    android:minResizeHeight="80dp"
    android:maxResizeWidth="320dp"
    android:maxResizeHeight="300dp"
    android:updatePeriodMillis="0"
    android:description="@string/widget_description"
    android:initialLayout="@layout/glance_default_loading_layout"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen"
    android:previewImage="@drawable/widget_preview" />
    <!-- widget_preview.png: скриншот M-размера, добавить в res/drawable-nodpi/ -->
```

---

## 4. Макеты трёх размеров

### S — Small (140×110dp, 2×2)

Дуолинго-style: маскот занимает половину, стрик крупно, одна быстрая кнопка.

```
┌───────────────────────────────┐
│ [маскот 56dp]   🔥 15         │
│                 серия         │
│ [кольца 64dp]   Зарядка 2/2  │
│ [──────── + Зарядка утро ────]│
└───────────────────────────────┘
```

Структура Glance:

```kotlin
@Composable
private fun SmallLayout(
    streak: Int,
    exCount: Int,
    exMorningDone: Boolean,
    mascotProvider: ImageProvider,
    ringsProvider: ImageProvider,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgWidget))
            .padding(10.dp)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = mascotProvider,
                contentDescription = "Заряд",
                modifier = GlanceModifier.size(52.dp),
            )
            Spacer(GlanceModifier.width(8.dp))
            Column {
                Text(
                    "🔥 $streak",
                    style = TextStyle(
                        color = ColorProvider(Accent),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    "серия",
                    style = TextStyle(color = ColorProvider(TextDim), fontSize = 11.sp),
                )
            }
        }
        Spacer(GlanceModifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                provider = ringsProvider,
                contentDescription = "прогресс",
                modifier = GlanceModifier.size(56.dp),
            )
            Spacer(GlanceModifier.width(8.dp))
            Text(
                "Зарядка $exCount/2",
                style = TextStyle(
                    color = ColorProvider(if (exCount == 2) Accent else TextMain),
                    fontSize = 13.sp,
                ),
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(if (!exMorningDone) Accent else SurfaceHigh))
                .cornerRadius(12.dp)
                .clickable(actionRunCallback<ToggleExMorningAction>())
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (!exMorningDone) "+ Зарядка утром" else "Утром ✓",
                style = TextStyle(
                    color = ColorProvider(if (!exMorningDone) BgWidget else TextDim),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}
```

---

### M — Medium (270×110dp, 4×2)

Три кольца + стрик + маскот + два переключателя.

```
┌─────────────────────────────────────────────────────┐
│ [маскот]  🔥 15  серия    [кольца 80dp]             │
│           Так держать!    зарядка учёба  зубы        │
│ [+ Зарядка утром]  [+ Зарядка вечером]              │
└─────────────────────────────────────────────────────┘
```

```kotlin
@Composable
private fun MediumLayout(
    streak: Int,
    mood: MascotMood,
    exCount: Int,
    studyMin: Int,
    teethCount: Int,
    exMorningDone: Boolean,
    exEveningDone: Boolean,
    mascotProvider: ImageProvider,
    ringsProvider: ImageProvider,
) {
    val phrase = when (mood) {
        MascotMood.CHARGED  -> "Заряжен на 100%!"
        MascotMood.DRAINING -> "Продолжай!"
        MascotMood.DRAINED  -> "Начни день!"
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgWidget))
            .padding(12.dp)
            .cornerRadius(16.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Маскот + стрик + фраза
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = mascotProvider,
                        contentDescription = "Заряд",
                        modifier = GlanceModifier.size(48.dp),
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Column {
                        Text(
                            "🔥 $streak",
                            style = TextStyle(
                                color = ColorProvider(Accent),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            phrase,
                            style = TextStyle(color = ColorProvider(TextDim), fontSize = 11.sp),
                        )
                    }
                }
            }
            // Кольца + подписи
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    provider = ringsProvider,
                    contentDescription = "кольца прогресса",
                    modifier = GlanceModifier.size(72.dp),
                )
                Row {
                    MiniRingLabel("💚 $exCount/2", ColorProvider(RingExercise))
                    Spacer(GlanceModifier.width(4.dp))
                    MiniRingLabel("🔵 ${studyMin}м", ColorProvider(RingStudy))
                    Spacer(GlanceModifier.width(4.dp))
                    MiniRingLabel("🩷 $teethCount/2", ColorProvider(RingTeeth))
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickToggleButton(
                text = if (!exMorningDone) "+ Утром" else "Утром ✓",
                done = exMorningDone,
                modifier = GlanceModifier.defaultWeight(),
                action = actionRunCallback<ToggleExMorningAction>(),
            )
            Spacer(GlanceModifier.width(6.dp))
            QuickToggleButton(
                text = if (!exEveningDone) "+ Вечером" else "Вечером ✓",
                done = exEveningDone,
                modifier = GlanceModifier.defaultWeight(),
                action = actionRunCallback<ToggleExEveningAction>(),
            )
        }
    }
}
```

---

### L — Large (270×240dp, 4×4)

Полный обзор: крупные кольца + маскот с фразой + все привычки + учёба + 2 кнопки + открыть приложение.

```
┌─────────────────────────────────────────────────────┐
│ [маскот 80dp]    🔥 15  серия                        │
│                  "Заряжен на 100%!"                  │
├───────────────────────────────────────────────────  │
│       [кольца 108dp — большие]                       │
│   Зарядка 2/2   Учёба 45мин   Зубы 2/2             │
├─────────────────────────────────────────────────────│
│ [+ Зарядка утром]      [+ Зарядка вечером]          │
│ [──────── Открыть Заряд ────────────────]           │
└─────────────────────────────────────────────────────┘
```

```kotlin
@Composable
private fun LargeLayout(
    streak: Int,
    mood: MascotMood,
    exCount: Int,
    studyMin: Int,
    teethCount: Int,
    exMorningDone: Boolean,
    exEveningDone: Boolean,
    mascotProvider: ImageProvider,
    ringsProvider: ImageProvider,   // рендерить в 108dp для L
) {
    val phrase = when (mood) {
        MascotMood.CHARGED  -> "Все кольца закрыты!"
        MascotMood.DRAINING -> "Ты почти там…"
        MascotMood.DRAINED  -> "Хватит ждать, начни!"
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgWidget))
            .padding(14.dp)
            .cornerRadius(20.dp),
    ) {
        // Шапка: маскот + стрик
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = mascotProvider,
                contentDescription = "Заряд",
                modifier = GlanceModifier.size(72.dp),
            )
            Spacer(GlanceModifier.width(12.dp))
            Column {
                Text(
                    "🔥 $streak",
                    style = TextStyle(
                        color = ColorProvider(Accent),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    "серия",
                    style = TextStyle(color = ColorProvider(TextDim), fontSize = 12.sp),
                )
                Text(
                    phrase,
                    style = TextStyle(color = ColorProvider(TextMain), fontSize = 13.sp),
                )
            }
        }
        Spacer(GlanceModifier.height(10.dp))

        // Большие кольца + метки
        Box(
            modifier = GlanceModifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ringsProvider,
                    contentDescription = "кольца прогресса",
                    modifier = GlanceModifier.size(100.dp),
                )
                Spacer(GlanceModifier.height(6.dp))
                Row {
                    RingLabelBlock("Зарядка", "$exCount/2", ColorProvider(RingExercise))
                    Spacer(GlanceModifier.width(8.dp))
                    RingLabelBlock("Учёба", "${studyMin}м", ColorProvider(RingStudy))
                    Spacer(GlanceModifier.width(8.dp))
                    RingLabelBlock("Зубы", "$teethCount/2", ColorProvider(RingTeeth))
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())

        // Быстрые действия
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickToggleButton(
                text = if (!exMorningDone) "+ Утром" else "Утром ✓",
                done = exMorningDone,
                modifier = GlanceModifier.defaultWeight(),
                action = actionRunCallback<ToggleExMorningAction>(),
            )
            Spacer(GlanceModifier.width(8.dp))
            QuickToggleButton(
                text = if (!exEveningDone) "+ Вечером" else "Вечером ✓",
                done = exEveningDone,
                modifier = GlanceModifier.defaultWeight(),
                action = actionRunCallback<ToggleExEveningAction>(),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(SurfaceHigh))
                .cornerRadius(12.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Открыть Заряд",
                style = TextStyle(color = ColorProvider(TextMain), fontSize = 14.sp),
            )
        }
    }
}
```

---

## 5. Вспомогательные composable

```kotlin
// Маленькая подпись под кольцом (S/M-размер)
@Composable
private fun MiniRingLabel(text: String, color: ColorProvider) {
    Text(text, style = TextStyle(color = color, fontSize = 10.sp))
}

// Блок «название + значение» (L-размер)
@Composable
private fun RingLabelBlock(title: String, value: String, color: ColorProvider) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = TextStyle(color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        Text(title, style = TextStyle(color = ColorProvider(TextDim), fontSize = 11.sp))
    }
}

// Кнопка быстрого действия
@Composable
private fun QuickToggleButton(
    text: String,
    done: Boolean,
    modifier: GlanceModifier,
    action: Action,
) {
    Box(
        modifier = modifier
            .background(ColorProvider(if (!done) Accent else SurfaceHigh))
            .cornerRadius(12.dp)
            .clickable(action)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = ColorProvider(if (!done) BgWidget else Accent),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
```

---

## 6. Цвета виджета

Виджет не использует `MaterialTheme` (в Glance нельзя). Все цвета — константы или `ColorProvider`.

```kotlin
// widget/WidgetColors.kt (новый файл)
package com.lexeler.zaryad.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider

// Зеркало из Theme.kt — только то, что нужно виджету
internal val Accent      = Color(0xFFB5FF3A)
internal val RingExercise = Color(0xFFB5FF3A)
internal val RingStudy    = Color(0xFF36D6E7)
internal val RingTeeth    = Color(0xFFFF4D8D)
internal val BgWidget     = Color(0xFF0B0E13)
internal val SurfaceHigh  = Color(0xFF1E2530)
internal val TextMain     = Color(0xFFF2F5F7)
internal val TextDim      = Color(0xFF9AA4B2)
```

Для `GlanceTheme` достаточно передавать `ColorProvider(color)` напрямую без `GlanceTheme`.
Если в будущем потребуется светлая тема виджета — заворачиваем в `GlanceTheme` с `ColorProviders(light=..., dark=...)`.

---

## 7. ActionCallback — быстрые действия

Паттерн уже используется в v1 (`ToggleExerciseAction`). Расширяем:

```kotlin
// widget/DayWidget.kt (расширение существующего файла)

class ToggleExMorningAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Graph.init(context)
        val today = todayEpochDay()
        Graph.repository.updateDay(today) { it.copy(exMorning = !it.exMorning) }
        DayWidget().update(context, glanceId)
        // updateDay уже вызывает notifyChanged() → DayWidget().updateAll()
        // .update() здесь — для немедленного отклика на конкретном экземпляре
    }
}

class ToggleExEveningAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Graph.init(context)
        val today = todayEpochDay()
        Graph.repository.updateDay(today) { it.copy(exEvening = !it.exEvening) }
        DayWidget().update(context, glanceId)
    }
}
```

**Важно:** `updateDay` → `notifyChanged()` → `DayWidget().updateAll()` из `ZaryadApp` уже обновляет все экземпляры. Дополнительный `DayWidget().update(context, glanceId)` нужен для немедленного отклика (без него пользователь видит «тормоз» на тапе).

---

## 8. Механизм обновления

Существующий паттерн в `ZaryadApp.kt` уже правильный:

```kotlin
Graph.repository.onChanged = {
    scope.launch { DayWidget().updateAll(applicationContext) }
}
```

`updateAll` вызывает `provideGlance` для каждого активного экземпляра → новые bitmap пересчитываются → RemoteViews обновляется.

**Когда вызывается:**
- После `repo.updateDay()` (любой тоггл привычки)
- После `repo.addSession()` (завершение таймера учёбы)

**Дополнительно нужно вызывать** при смене дня (midnight). Текущий виджет этого не делает. В `ZaryadApp.onCreate` или в будущем `WorkManager`-задании нужно:

```kotlin
// В ZaryadApp, при запуске — обновить виджет (гарантируем актуальный день)
scope.launch { DayWidget().updateAll(applicationContext) }
```

В `day_widget_info.xml` `android:updatePeriodMillis="0"` — системного периодического обновления нет, что правильно (батарея). Полагаемся на `onChanged`.

---

## 9. Рендер bitmap с учётом размера виджета

Для каждого из трёх размеров виджету нужны bitmap разного размера:

| Размер виджета | Кольца, dp | Маскот, dp | Кольца, px (density=2) | Маскот, px |
|---|---|---|---|---|
| S (140×110) | 56dp | 52dp | 112px | 104px |
| M (270×110) | 72dp | 48dp | 144px | 96px |
| L (270×240) | 100dp | 72dp | 200px | 144px |

С `SizeMode.Responsive` composable вызывается **для каждого размера одновременно**. `provideGlance` тоже может быть вызван несколько раз если активны несколько экземпляров разных размеров. Bitmap создаётся один раз на вызов `provideGlance` → передаётся через замыкание в `provideContent`.

Чтобы bitmap соответствовал размеру, который будет отображён, нужно либо:

**Вариант A (рекомендуется):** рендерить bitmap «с запасом» (самый большой — 100dp × 2 = 200px) для всех размеров. Glance масштабирует `ImageProvider(bitmap)` по `GlanceModifier.size(...)`. Одно bitmap на вызов → проще.

**Вариант B:** рендерить несколько bitmap — по одному для каждого размера, передавать через `GlanceAppWidgetState` или через кастомный `GlanceStateDefinition`. Сложнее, оптимальнее для памяти.

Рекомендуется **Вариант A** для первой итерации.

---

## 10. Итоговая структура файлов

```
widget/
├── DayWidget.kt          — перепишем: GlanceAppWidget + Receiver + все ActionCallback
├── WidgetBitmaps.kt      — новый: renderRingsBitmap(), renderMascotBitmap(), MascotMood, determineMood()
└── WidgetColors.kt       — новый: цветовые константы для виджета (без MaterialTheme)
```

Ничего нового в `AndroidManifest.xml` добавлять не нужно (ActionCallback'и регистрируются через Glance автоматически).

---

## 11. Что точно работает в v1 и остаётся

- `DayWidgetReceiver` как `GlanceAppWidgetReceiver` — без изменений
- `Graph.init(context)` перед обращением к данным — без изменений
- `DayWidget().updateAll(context)` из `ZaryadApp.onChanged` — без изменений
- `actionStartActivity<MainActivity>()` для открытия приложения — без изменений
- `day_widget_info.xml` — без изменений (уже покрывает все три размера)

---

## 12. Порядок реализации

1. Создать `widget/WidgetBitmaps.kt` — функции рендеринга (без Glance, только `android.graphics`)
2. Создать `widget/WidgetColors.kt` — константы
3. Переписать `widget/DayWidget.kt`:
   - Добавить `override val sizeMode = SizeMode.Responsive(...)`
   - В `provideGlance`: рендерить bitmap, передавать в `provideContent`
   - Добавить `SmallLayout`, `MediumLayout`, `LargeLayout` composable
   - Добавить `ToggleExMorningAction`, `ToggleExEveningAction`, `QuickToggleButton`, etc.
4. Убрать старый `ToggleExerciseAction` (был — заменён двумя раздельными)
5. Проверить: после toggle обновляется только нажатый экземпляр + все через `onChanged`

---

## Источники

- [Build UI with Glance — Android Developers](https://developer.android.com/develop/ui/compose/glance/build-ui)
- [Glance Releases (1.1.0 / 1.1.1 notes)](https://developer.android.com/jetpack/androidx/releases/glance)
- [Implement a Glance theme](https://developer.android.com/develop/ui/compose/glance/theme)
- [android/user-interface-samples — ImageGlanceWidget.kt](https://github.com/android/user-interface-samples/blob/main/AppWidget/app/src/main/java/com/example/android/appwidget/glance/image/ImageGlanceWidget.kt)
- [Glance SizeMode documentation](https://composables.com/docs/androidx.glance/glance-appwidget/interfaces/SizeMode)
- [Duolingo widget blog post](https://blog.duolingo.com/widget-feature/)
- [Demystifying Jetpack Glance for app widgets](https://medium.com/androiddevelopers/demystifying-jetpack-glance-for-app-widgets-8fbc7041955c)
