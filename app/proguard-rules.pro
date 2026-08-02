-keep class ai.onnxruntime.** { *; }
-keep class com.microsoft.onnxruntime.extensions.** { *; }

# R8 Full Mode: ViewModels werden per Reflexion instanziiert (viewModel()).
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
# Sherpa/LiteRT JNI-Einstiegspunkte.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
