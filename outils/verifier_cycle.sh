#!/usr/bin/env bash
# Compile le moteur de cycle (logique pure Kotlin) avec la vérification JVM et l'exécute.
set -euo pipefail
cd "$(dirname "$0")/.."
KC=$(ls ~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compiler-embeddable/2.0.21/*/kotlin-compiler-embeddable-2.0.21.jar | head -1)
STD=$(find ~/.gradle/caches -name 'kotlin-stdlib-2.0.21.jar' | head -1)
COR=$(find ~/.gradle -name 'kotlinx-coroutines-core-jvm-*.jar' | head -1)
TROVE=$(find ~/.gradle/caches/modules-2 -name 'trove4j-*.jar' | head -1)
ANN=$(find ~/.gradle/caches/modules-2/files-2.1/org.jetbrains/annotations -name 'annotations-*.jar' | head -1)
OUT=$(mktemp -d)
java -cp "$KC:$STD:$COR:$TROVE:$ANN" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -nowarn -no-stdlib -no-reflect -classpath "$STD" -d "$OUT/verif.jar"   app/src/main/java/com/yusufibin/loisdupouvoir/MoteurCycle.kt outils/VerificationCycle.kt > "$OUT/compile.log" 2>&1   || { cat "$OUT/compile.log"; exit 1; }
java -cp "$OUT/verif.jar:$STD" VerificationCycleKt
