# Keep Android resources & IME entrypoints for R8 release optimization
-keep class rkr.simplekeyboard.inputmethod.R
-keep class rkr.simplekeyboard.inputmethod.latin.LatinIME { *; }
-keep class rkr.simplekeyboard.inputmethod.latin.settings.SettingsActivity { *; }
-keep class rkr.simplekeyboard.inputmethod.latin.SystemBroadcastReceiver { *; }
-keep class rkr.simplekeyboard.inputmethod.keyboard.MainKeyboardView {
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keep class rkr.simplekeyboard.inputmethod.keyboard.MoreKeysKeyboardView {
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keep class rkr.simplekeyboard.inputmethod.latin.InputView {
    public <init>(android.content.Context, android.util.AttributeSet);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepattributes *Annotation*