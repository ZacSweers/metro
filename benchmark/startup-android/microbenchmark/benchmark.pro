# Keep the instrumentation harness and JUnit entry points while optimizing the workload.
-keep class dev.zacsweers.metro.benchmark.startup.android.GraphInitMicroBenchmark { *; }
-keep class androidx.benchmark.** { *; }
-keep class androidx.test.** { *; }
-keep class org.junit.** { *; }
-keep class junit.** { *; }
