# Kepler Todo Android keeps its default rules; nothing to strip for now.
# Keep AndroidViewModel subclasses whose (Application) constructor is invoked reflectively.
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
