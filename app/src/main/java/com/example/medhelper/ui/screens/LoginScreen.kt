package com.example.medhelper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as dpLerp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.R
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.M3DecelerateEasing
import com.example.medhelper.ui.components.M3StandardEasing
import com.example.medhelper.viewmodels.AuthViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun LoginScreen(
    navController: NavController,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val motion = LocalMotionConfig.current
    val density = LocalDensity.current

    var loginIdentifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var userTriggeredLogin by remember { mutableStateOf(false) }
    var morphActive by remember { mutableStateOf(false) }

    val isLoading by authViewModel.isLoading.collectAsState()
    val error by authViewModel.error.collectAsState()
    val authToken by authViewModel.authToken.collectAsState()

    // Android XML resource values for Pattern 6 Login-to-Navbar Morph
    val fadeDuration = integerResource(R.integer.main_login_button_fade_duration)
    val shrinkDuration = integerResource(R.integer.shrink_duration)
    val fillDelay = integerResource(R.integer.fill_delay)
    val fillDuration = integerResource(R.integer.fill_duration)
    val translateDuration = integerResource(R.integer.translate_duration)
    val shrinkSize = dimensionResource(R.dimen.shrink_size)

    // Measured layout coordinates for exact proxy alignment
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    var btnX by remember { mutableFloatStateOf(0f) }
    var btnY by remember { mutableFloatStateOf(0f) }
    var btnWidthPx by remember { mutableFloatStateOf(0f) }
    var btnHeightPx by remember { mutableFloatStateOf(0f) }

    // 4-Stage Choreography Animatables
    val labelAlpha = remember { Animatable(1f) }
    val shrinkProgress = remember { Animatable(0f) }
    val translateProgress = remember { Animatable(0f) }
    val fillProgress = remember { Animatable(0f) }
    val loginLayerAlpha = remember { Animatable(1f) }

    val signInPurple = Color(0xFF6750A4)
    val navbarPurple200 = Color(0xFFBB86FC)
    val navbarHeight = 80.dp

    LaunchedEffect(Unit) {
        authViewModel.clearError()
        authViewModel.resetRegistrationSuccess()
        visible = true
    }

    LaunchedEffect(authToken) {
        if (authToken == null) return@LaunchedEffect

        if (!userTriggeredLogin || btnWidthPx <= 0f || rootWidthPx <= 0f) {
            navController.navigate("dashboard") {
                popUpTo("login") { inclusive = true }
            }
            return@LaunchedEffect
        }

        if (motion.reducedMotion) {
            loginLayerAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = motion.scaleMs(220), easing = M3StandardEasing)
            )
            navController.navigate("dashboard") {
                popUpTo("login") { inclusive = true }
            }
            return@LaunchedEffect
        }

        morphActive = true

        // Stage 1: Text Fade (0 - 250ms)
        labelAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = motion.scaleMs(fadeDuration), easing = LinearEasing)
        )

        // Stage 2: Shrink (250 - 750ms) & TranslateY (250 - 1500ms)
        val shrinkJob = launch {
            shrinkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.scaleMs(shrinkDuration), easing = M3DecelerateEasing)
            )
        }
        val translateJob = launch {
            translateProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.scaleMs(translateDuration), easing = M3DecelerateEasing)
            )
        }

        // Stage 3: Explode & Morph (fill_delay = 250ms after shrink -> 1000 - 1500ms)
        val fillJob = launch {
            delay(motion.scaleMs(shrinkDuration + fillDelay).toLong())
            fillProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.scaleMs(fillDuration), easing = M3DecelerateEasing)
            )
        }

        shrinkJob.join()
        translateJob.join()
        fillJob.join()

        // Stage 4: Activity Reveal (1500ms+)
        loginLayerAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = motion.scaleMs(280), easing = M3StandardEasing)
        )

        navController.navigate("dashboard") {
            popUpTo("login") { inclusive = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { coords ->
                rootWidthPx = coords.size.width.toFloat()
                rootHeightPx = coords.size.height.toFloat()
            }
    ) {
        // Underlying BottomNavigationView surface revealed during Stage 4
        if (morphActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navbarHeight)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(navbarPurple200)
            )
        }

        // LoginActivity foreground layer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(loginLayerAlpha.value)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (motion.reducedMotion) fadeIn(tween(180)) else fadeIn(tween(motion.scaleMs(240))) + slideInVertically { -24 }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Med Help Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Med Help",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Smart family medication & care companion",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedVisibility(
                visible = visible,
                enter = if (motion.reducedMotion) fadeIn(tween(180)) else fadeIn(tween(motion.scaleMs(260))) + slideInVertically { 32 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = loginIdentifier,
                                onValueChange = { loginIdentifier = it },
                                label = { Text("Email or Username") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                enabled = !morphActive,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = PasswordVisualTransformation(),
                                enabled = !morphActive,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            AnimatedVisibility(visible = error != null) {
                                error?.let { errorMessage ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = errorMessage,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    userTriggeredLogin = true
                                    authViewModel.login(loginIdentifier, password)
                                },
                                enabled = !isLoading && !morphActive,
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = signInPurple,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .alpha(if (morphActive) 0f else 1f)
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        btnX = pos.x
                                        btnY = pos.y
                                        btnWidthPx = coords.size.width.toFloat()
                                        btnHeightPx = coords.size.height.toFloat()
                                    }
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Text("Sign in", style = MaterialTheme.typography.titleMedium)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "New to Med Help?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { navController.navigate("register") },
                                    enabled = !morphActive
                                ) {
                                    Text("Create Account")
                                }
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Secure Family Sync",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Sign in with your account to sync reminders, stock counts, and family profiles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // Morph Proxy Overlay aligned over Sign in button
        if (morphActive && btnWidthPx > 0f && rootWidthPx > 0f) {
            val startW = with(density) { btnWidthPx.toDp() }
            val startH = with(density) { btnHeightPx.toDp() }
            val fullW = with(density) { rootWidthPx.toDp() }

            val shrunkW = dpLerp(startW, shrinkSize, shrinkProgress.value)
            val shrunkH = dpLerp(startH, shrinkSize, shrinkProgress.value)
            val currentW = dpLerp(shrunkW, fullW, fillProgress.value)
            val currentH = dpLerp(shrunkH, navbarHeight, fillProgress.value)

            val topRadius = if (fillProgress.value > 0f) {
                dpLerp(999.dp, 20.dp, fillProgress.value)
            } else {
                dpLerp(24.dp, 999.dp, shrinkProgress.value)
            }
            val bottomRadius = if (fillProgress.value > 0f) {
                dpLerp(999.dp, 0.dp, fillProgress.value)
            } else {
                dpLerp(24.dp, 999.dp, shrinkProgress.value)
            }

            val navHeightPx = with(density) { navbarHeight.toPx() }
            val startCenterX = btnX + btnWidthPx / 2f
            val startCenterY = btnY + btnHeightPx / 2f
            val targetCenterX = rootWidthPx / 2f
            val targetCenterY = rootHeightPx - navHeightPx / 2f

            val currentCenterX = startCenterX + (targetCenterX - startCenterX) * fillProgress.value
            val currentCenterY = startCenterY + (targetCenterY - startCenterY) * translateProgress.value

            val currentWPx = with(density) { currentW.toPx() }
            val currentHPx = with(density) { currentH.toPx() }
            val offsetX = (currentCenterX - currentWPx / 2f).roundToInt()
            val offsetY = (currentCenterY - currentHPx / 2f).roundToInt()

            val currentColor = colorLerp(signInPurple, navbarPurple200, fillProgress.value)

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(width = currentW, height = currentH)
                    .clip(
                        RoundedCornerShape(
                            topStart = topRadius,
                            topEnd = topRadius,
                            bottomStart = bottomRadius,
                            bottomEnd = bottomRadius
                        )
                    )
                    .background(currentColor)
                    .alpha(loginLayerAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                if (labelAlpha.value > 0.01f) {
                    Text(
                        text = "Sign in",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = labelAlpha.value)
                    )
                }
            }
        }
    }
}
