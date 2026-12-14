package com.example.medhelper.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.medhelper.ui.theme.EmeraldSuccess
import com.example.medhelper.ui.theme.SkySecondary
import com.example.medhelper.ui.theme.TealPrimary
import com.example.medhelper.util.MedFrequency
import com.example.medhelper.util.ScheduleHelper
import com.example.medhelper.util.TimeSlot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
val M3DecelerateEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
val M3AccelerateEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)
val M3StandardEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

data class MotionConfig(
    val reducedMotion: Boolean = false,
    val slowMo: Boolean = false
) {
    fun scaleMs(ms: Int): Int = if (slowMo) ms * 2 else ms
}

val LocalMotionConfig = compositionLocalOf { MotionConfig() }

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val mainBottomNavItems = listOf(
    BottomNavItem("dashboard", "Dashboard", Icons.Default.Home),
    BottomNavItem("family", "Family", Icons.Default.Person),
    BottomNavItem("doctors", "Doctors", Icons.Default.Phone),
    BottomNavItem("more", "More", Icons.Default.Menu)
)

@Composable
fun MedHelperBottomBar(
    currentRoute: String?,
    navController: NavController
) {
    val motion = LocalMotionConfig.current
    val selectedIndex = remember(currentRoute) {
        mainBottomNavItems.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                val slotWidth = maxWidth / mainBottomNavItems.size
                val pillWidth = 52.dp
                val targetPillX = (slotWidth * selectedIndex) + (slotWidth - pillWidth) / 2f
                val animatedPillX by animateDpAsState(
                    targetValue = targetPillX,
                    animationSpec = if (motion.reducedMotion) {
                        tween(motion.scaleMs(140))
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    },
                    label = "nav_gliding_pill"
                )

                // Gliding Material You pill behind selected tab icon
                Box(
                    modifier = Modifier
                        .offset(x = animatedPillX, y = 2.dp)
                        .size(width = pillWidth, height = 32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    mainBottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.1f else 1f,
                            animationSpec = if (motion.reducedMotion) tween(100)
                            else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "nav_icon_scale_${item.route}"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(motion.scaleMs(200)),
                            label = "nav_tint_${item.route}"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (currentRoute != item.route) {
                                        navController.navigate(item.route) {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier.height(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                            translationY = if (selected) -1.5f else 0f
                                        }
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MPlusBrandBadge(
    modifier: Modifier = Modifier,
    sizeDp: Int = 36
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.36f).dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(TealPrimary, SkySecondary)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "M+",
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (sizeDp * 0.36f).sp,
            letterSpacing = (-0.5).sp
        )
    }
}

@Composable
fun CelestialThemeButton(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toggleDesc = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode"
    val motion = LocalMotionConfig.current
    val rotation by animateFloatAsState(
        targetValue = if (isDark) -24f else 0f,
        animationSpec = if (motion.reducedMotion) tween(120)
        else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "celestial_rotate"
    )
    val iconTint = MaterialTheme.colorScheme.onSurface
    val surfaceBg = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .size(40.dp)
            .semantics { contentDescription = toggleDesc }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation }
            ) {
                if (!isDark) {
                    // Sun icon when in Light mode
                    val r = size.minDimension * 0.22f
                    drawCircle(
                        color = iconTint,
                        radius = r,
                        style = Stroke(width = 1.9.dp.toPx())
                    )
                    val inner = size.minDimension * 0.33f
                    val outer = size.minDimension * 0.47f
                    for (i in 0 until 8) {
                        val angle = (i * 45.0) * (PI / 180.0)
                        val sx = center.x + (inner * cos(angle)).toFloat()
                        val sy = center.y + (inner * sin(angle)).toFloat()
                        val ex = center.x + (outer * cos(angle)).toFloat()
                        val ey = center.y + (outer * sin(angle)).toFloat()
                        drawLine(
                            color = iconTint,
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 1.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    // Crescent moon icon when in Dark mode
                    val r = size.minDimension * 0.41f
                    drawCircle(color = iconTint, radius = r)
                    drawCircle(
                        color = surfaceBg,
                        radius = r * 0.82f,
                        center = Offset(center.x + r * 0.44f, center.y - r * 0.28f)
                    )
                }
            }
        }
    }
}

@Composable
fun MedHelperTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    showBrandEmblem: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    extraActions: (@Composable RowScope.() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBack && onBackClick != null) {
                        Surface(
                            onClick = onBackClick,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    } else if (onMenuClick != null) {
                        Surface(
                            onClick = onMenuClick,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Menu",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    if (showBrandEmblem) {
                        MPlusBrandBadge(sizeDp = 36)
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showBrandEmblem) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (showBrandEmblem) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (extraActions != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        extraActions()
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
fun GlidingSubTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val motion = LocalMotionConfig.current

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val animatedOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex.coerceIn(0, tabs.lastIndex),
                animationSpec = if (motion.reducedMotion) tween(motion.scaleMs(140))
                else spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "sub_tab_pill"
            )

            Box(
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(tabWidth)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, title ->
                    val active = index == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(motion.scaleMs(180)),
                        label = "sub_tab_color_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTabSelected(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdherenceHeroCard(
    takenCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    lowStockCount: Int = 0,
    nextAlarmLabel: String? = null,
    onLowStockClick: (() -> Unit)? = null,
    onCatalogClick: (() -> Unit)? = null
) {
    val motion = LocalMotionConfig.current
    val safeTotal = totalCount.coerceAtLeast(1)
    val targetProgress = (takenCount.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(
            durationMillis = if (motion.reducedMotion) 180 else motion.scaleMs(700),
            easing = M3EmphasizedEasing
        ),
        label = "adherence_ring"
    )
    val percentage = (animatedProgress * 100).toInt()
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val shimmerOffset = if (motion.reducedMotion) -1f else {
        val inf = rememberInfiniteTransition(label = "bar_shimmer")
        inf.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = motion.scaleMs(2600), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        ).value
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Top multi-stop accent ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(TealPrimary, SkySecondary, EmeraldSuccess)
                        )
                    )
            )

            // Soft organic decorative wave on the bottom
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .align(Alignment.BottomCenter)
            ) {
                val w = size.width
                val h = size.height
                val wavePath = Path().apply {
                    moveTo(0f, h * 0.78f)
                    cubicTo(w * 0.25f, h * 0.65f, w * 0.55f, h * 0.92f, w, h * 0.72f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path = wavePath, color = primaryColor.copy(alpha = 0.06f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TODAY'S ADHERENCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$takenCount of $totalCount Doses Logged",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (percentage >= 80) "Great consistency today!" else "Offline Room store synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier.size(60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = stroke
                            )
                        }
                        Text(
                            text = "$percentage%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Shimmering adherence progress pill bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(2.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceAtLeast(0.06f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                    ) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(primaryColor, secondaryColor)
                            )
                        )
                        if (shimmerOffset >= -0.35f) {
                            val sx = size.width * shimmerOffset
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.48f),
                                        Color.Transparent
                                    ),
                                    startX = sx - size.width * 0.25f,
                                    endX = sx + size.width * 0.25f
                                )
                            )
                        }
                    }
                }

                // 3-Stat Medication Strip (Next Dose | Low Stock | DGDA Catalog)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Scheduled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                            Text(
                                text = nextAlarmLabel ?: "$totalCount Meds",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onLowStockClick != null) Modifier.clickable(onClick = onLowStockClick)
                                else Modifier
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Low Stock",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "$lowStockCount Med${if (lowStockCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (lowStockCount > 0) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onCatalogClick != null) Modifier.clickable(onClick = onCatalogClick)
                                else Modifier
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "DGDA DB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "33,038",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StockProgressBar(
    stockCount: Int,
    lowStockThreshold: Int = 5,
    maxStock: Int = 20,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionConfig.current
    val ratio = (stockCount.toFloat() / maxStock.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(
            durationMillis = if (motion.reducedMotion) 160 else motion.scaleMs(450),
            easing = M3DecelerateEasing
        ),
        label = "stock_progress"
    )
    val barColor = when {
        stockCount <= 2 -> MaterialTheme.colorScheme.error
        stockCount <= lowStockThreshold -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Stock Progress",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$stockCount / $maxStock remaining",
                style = MaterialTheme.typography.labelMedium,
                color = if (stockCount <= lowStockThreshold) barColor else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedRatio },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector = Icons.Default.Info,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SkeletonCardPlaceholder(
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 88.dp
) {
    val motion = LocalMotionConfig.current
    val alpha = if (motion.reducedMotion) {
        0.5f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "skeleton_pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = motion.scaleMs(1100), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton_alpha"
        ).value
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = alpha))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = alpha))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DoseScheduleConfigurator(
    schedule: String,
    onScheduleChange: (String) -> Unit,
    resetKey: Any = Unit,
    modifier: Modifier = Modifier
) {
    var selectedFrequency by remember(resetKey) {
        mutableStateOf(ScheduleHelper.parseFrequency(schedule))
    }
    var selectedSlots by remember(resetKey) {
        mutableStateOf(ScheduleHelper.parseSlots(schedule, ScheduleHelper.parseFrequency(schedule)))
    }
    var slotTimes by remember(resetKey) {
        mutableStateOf(ScheduleHelper.parseSlotTimes(schedule, ScheduleHelper.parseSlots(schedule)))
    }
    var editingSlot by remember { mutableStateOf<TimeSlot?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Daily Frequency",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MedFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = selectedFrequency == freq,
                    onClick = {
                        selectedFrequency = freq
                        selectedSlots = freq.defaultSlots
                        onScheduleChange(ScheduleHelper.formatSchedule(freq, freq.defaultSlots, slotTimes))
                    },
                    shape = RoundedCornerShape(50),
                    label = { Text(freq.chipLabel, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Text(
            text = "Dose Times (${selectedSlots.size}x/day)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeSlot.entries.forEach { slot ->
                val isSelected = slot in selectedSlots
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val nextSlots = if (selectedFrequency == MedFrequency.ONCE_DAILY || selectedFrequency == MedFrequency.WEEKLY) {
                            setOf(slot)
                        } else {
                            if (isSelected && selectedSlots.size > 1) selectedSlots - slot
                            else if (!isSelected) selectedSlots + slot
                            else selectedSlots
                        }
                        selectedSlots = nextSlots
                        if (selectedFrequency != MedFrequency.WEEKLY) {
                            selectedFrequency = when (nextSlots.size) {
                                1 -> MedFrequency.ONCE_DAILY
                                2 -> MedFrequency.TWICE_DAILY
                                else -> MedFrequency.THREE_TIMES
                            }
                        }
                        onScheduleChange(ScheduleHelper.formatSchedule(selectedFrequency, nextSlots, slotTimes))
                    },
                    shape = RoundedCornerShape(50),
                    label = { Text(slot.label, fontWeight = FontWeight.Bold) }
                )
            }
        }

        val orderedSlots = TimeSlot.entries.filter { it in selectedSlots }
        Text(
            text = "Notification Alarm Times (${orderedSlots.size})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            orderedSlots.forEach { slot ->
                val (h, m) = slotTimes[slot] ?: (slot.defaultHour to slot.defaultMinute)
                val formatted = ScheduleHelper.formatTime12h(h, m)
                Surface(
                    onClick = { editingSlot = slot },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${slot.label} Reminder",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusChip(
                                text = formatted,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Change ${slot.label} Time",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = schedule,
            onValueChange = onScheduleChange,
            label = { Text("Schedule Summary") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }

    editingSlot?.let { slot ->
        val (initH, initM) = slotTimes[slot] ?: (slot.defaultHour to slot.defaultMinute)
        val timePickerState = rememberTimePickerState(
            initialHour = initH,
            initialMinute = initM,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Set ${slot.label} Alarm", fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedTimes = slotTimes.toMutableMap().apply {
                            this[slot] = timePickerState.hour to timePickerState.minute
                        }
                        slotTimes = updatedTimes
                        onScheduleChange(ScheduleHelper.formatSchedule(selectedFrequency, selectedSlots, updatedTimes))
                        editingSlot = null
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Cancel") }
            }
        )
    }
}
