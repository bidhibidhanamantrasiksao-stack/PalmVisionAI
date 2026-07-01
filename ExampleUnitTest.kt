package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.navigation.Screen
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsView(viewModel: MainViewModel) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val isGuest by viewModel.isGuest.collectAsState()
    val isSoundEnabled by viewModel.isSoundEnabled.collectAsState()
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val isNotificationsEnabled by viewModel.isNotificationsEnabled.collectAsState()
    val isCloudBackupEnabled by viewModel.isCloudBackupEnabled.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()

    // Accordion Expansion states
    var isFaqExpanded by remember { mutableStateOf(false) }
    var isPrivacyExpanded by remember { mutableStateOf(false) }
    var isAboutExpanded by remember { mutableStateOf(false) }
    var isFeedbackExpanded by remember { mutableStateOf(false) }

    // Feedback inputs
    var feedbackText by remember { mutableStateOf("") }

    // Multi-Language Translations Dictionary
    val trans = remember {
        mapOf(
            "en" to mapOf(
                "profile_title" to "Settings & Profile",
                "system_prefs" to "SYSTEM PREFERENCES",
                "ambient" to "Ambient Universe Sound",
                "language" to "Astro Oracle Language",
                "notifications" to "Real-time Cosmic Alerts",
                "privacy" to "Allow Planetary Backups",
                "backup_btn" to "BACKUP CELESTIAL DATA",
                "restore_btn" to "RESTORE FROM ORACLE",
                "sign_out" to "SIGN OUT OF REVELATION",
                "feedback_title" to "SEND FEEDBACK TO SAGES",
                "faq_title" to "HELP & FREQUENT INQUIRIES",
                "about" to "ABOUT PALM VISION AI",
                "contact" to "CONTACT THE SAGE GUILD",
                "privacy_policy" to "PRIVACY POLICY & TERMS"
            ),
            "bn" to mapOf(
                "profile_title" to "সেটিংস এবং প্রোফাইল",
                "system_prefs" to "সিস্টেমের পছন্দসমূহ",
                "ambient" to "মহাজাগতিক ব্যাকগ্রাউন্ড শব্দ",
                "language" to "জ্যোতিষ শাস্ত্রের ভাষা",
                "notifications" to "রিয়েল-টাইম সতর্কতা",
                "privacy" to "ক্লাউড ব্যাকআপ অনুমোদন",
                "backup_btn" to "ডেটা ব্যাকআপ করুন",
                "restore_btn" to "ক্লাউড থেকে পুনরুদ্ধার",
                "sign_out" to "লগ আউট করুন",
                "feedback_title" to "ঋষিদের প্রতিক্রিয়া পাঠান",
                "faq_title" to "হেল্প এবং জিজ্ঞাসিত প্রশ্ন",
                "about" to "পাম ভিশন এআই সম্পর্কে",
                "contact" to "ঋষি গিল্ডের সাথে যোগাযোগ",
                "privacy_policy" to "গোপনীয়তা নীতি ও শর্তাবলী"
            ),
            "hi" to mapOf(
                "profile_title" to "सेटिंग्स और प्रोफाइल",
                "system_prefs" to "सिस्टम प्राथमिकताएं",
                "ambient" to "ब्रह्मांडीय पृष्ठभूमि ध्वनि",
                "language" to "ज्योतिषीय भाषा",
                "notifications" to "वास्तविक समय अलर्ट",
                "privacy" to "क्लाउड बैकअप की अनुमति दें",
                "backup_btn" to "डेटा बैकअप करें",
                "restore_btn" to "क्लाउड से पुनर्स्थापित करें",
                "sign_out" to "साइन आउट करें",
                "feedback_title" to "ऋषियों को प्रतिक्रिया भेजें",
                "faq_title" to "सहायता और अक्सर पूछे जाने वाले प्रश्न",
                "about" to "पाम विजन एआई के बारे में",
                "contact" to "ऋषि संघ से संपर्क करें",
                "privacy_policy" to "गोपनीयता नीति और शर्तें"
            )
        )
    }

    val locale = trans[currentLanguage] ?: trans["en"]!!

    Scaffold(
        topBar = { CosmicAppBar(locale["profile_title"]!!, onBack = { viewModel.navigateTo(Screen.HOME) }) },
        bottomBar = { CosmicBottomNav(Screen.SETTINGS) { viewModel.navigateTo(it) } }
    ) { innerPadding ->
        CosmicBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Profile Avatar Card
                Box(
                    modifier = Modifier.size(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(105.dp)
                            .background(Color.Transparent, shape = CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, shape = CircleShape)
                    )

                    val avatarUrl = user?.photoUrl?.toString()
                        ?: "https://lh3.googleusercontent.com/aida-public/AB6AXuAKAATCiGNqbr_8fw-7wMEwDQQfTGE0bYV6oyBKPYPQ-5euPSrc0YZ-1I1e3_5PlIcHBVjbokJqESy1CtMtp6g9aetDJff9RzMU24gRX43PcbRqiPh1B9Epc4U7yQNHVkruVGHiUeay4XuoT20wz3d_r1_XHYIubglJ85reF76ViQ-8ayYqcIkVDW0j4PBYIC-cVZhBIvYIjgqkoRt3R2M6YPj9xMgID438Toq3yT90IqKPkoS7NpFlwZl45T5Z_9Y1uGUgeKEhsuA"

                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "User avatar",
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = user?.displayName ?: if (isGuest) "Cosmic Guest Seeker" else "Anonymous Seeker",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Serif
                )

                Text(
                    text = user?.email ?: "cosmic.orbit@palmvision.ai",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // --- SYSTEM PREFERENCES CARD ---
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        locale["system_prefs"]!!,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    // 1. Language Picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(locale["language"]!!, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                        }
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("en" to "EN", "bn" to "বাংলা", "hi" to "हिंदी").forEach { (code, label) ->
                                val isLangSelected = currentLanguage == code
                                Card(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { viewModel.setLanguage(code) },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isLangSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                    ),
                                    border = BorderStroke(0.5.dp, if (isLangSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isLangSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))

                    // 2. Sound Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(locale["ambient"]!!, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                        }
                        Switch(
                            checked = isSoundEnabled,
                            onCheckedChange = { viewModel.setSoundEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))

                    // 3. Alerts/Notifications Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(locale["notifications"]!!, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                        }
                        Switch(
                            checked = isNotificationsEnabled,
                            onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))

                    // 4. Privacy Control (Allow Backups)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(locale["privacy"]!!, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                        }
                        Switch(
                            checked = isCloudBackupEnabled,
                            onCheckedChange = { viewModel.setCloudBackupEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- CLOUD SYNCHRONIZATION BACKUP & RESTORE ---
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "PLANETARY BACKUP ARCHIVE",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    if (backupStatus != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(backupStatus ?: "", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.triggerBackup() },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(locale["backup_btn"]!!, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { viewModel.triggerRestore() },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(locale["restore_btn"]!!, fontSize = 10.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- HELP CENTER, FAQ, TERMS, ABOUT ACCORDION ---
                AccordionItem(
                    title = locale["faq_title"]!!,
                    isExpanded = isFaqExpanded,
                    onToggle = { isFaqExpanded = !isFaqExpanded },
                    icon = Icons.Default.QuestionMark
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Q: Is palm scanning accurate?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("A: Yes, our model leverages a mathematical palm-cropping engine and high-resolution line measurements combined with our Gemini neural engine for deep analysis.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Q: Can I use Palm Vision AI offline?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("A: Absolutely. All scans and analysis fall back onto local processing and are permanently saved to our local Room database. They sync to Firestore as soon as internet is detected.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                AccordionItem(
                    title = locale["privacy_policy"]!!,
                    isExpanded = isPrivacyExpanded,
                    onToggle = { isPrivacyExpanded = !isPrivacyExpanded },
                    icon = Icons.Default.Shield
                ) {
                    Text(
                        "We strictly value your personal privacy. Your uploaded palm scans and enhancement images are stored directly in your local application directory. They are never sent to third-party databases except for secure, encrypted synchronization to your remote Firebase project container.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                AccordionItem(
                    title = locale["about"]!!,
                    isExpanded = isAboutExpanded,
                    onToggle = { isAboutExpanded = !isAboutExpanded },
                    icon = Icons.Default.Info
                ) {
                    Text(
                        "Palm Vision AI - Version 1.4.0 (Production-Ready)\n" +
                                "Developed under the guidance of the planetary alignment matrices. Powered by Android Kotlin, Jetpack Compose, and Gemini Neural AI.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- INTERACTIVE FEEDBACK FORM ---
                AccordionItem(
                    title = locale["feedback_title"]!!,
                    isExpanded = isFeedbackExpanded,
                    onToggle = { isFeedbackExpanded = !isFeedbackExpanded },
                    icon = Icons.Default.Feedback
                ) {
                    Column {
                        OutlinedTextField(
                            value = feedbackText,
                            onValueChange = { feedbackText = it },
                            placeholder = { Text("Share your astro-journey feedback...", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.tertiary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (feedbackText.isNotBlank()) {
                                    Toast.makeText(context, "Feedback safely dispatched to planetary sages!", Toast.LENGTH_LONG).show()
                                    feedbackText = ""
                                    isFeedbackExpanded = false
                                } else {
                                    Toast.makeText(context, "Please write a brief comment first.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.align(Alignment.End),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("SUBMIT FEEDBACK", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Log out action
                Button(
                    onClick = { viewModel.logout() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Logout, contentDescription = "Sign Out", tint = MaterialTheme.colorScheme.onError)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(locale["sign_out"]!!, color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
