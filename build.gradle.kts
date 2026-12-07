plugins {
    id("com.android.application") version "9.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}

// Every module output lives under the root build/ directory. Delete the whole tree
// here so a single root `clean` resets all of them.
tasks.register<Delete>("clean") {
    description = "Delete the root build/ directory."
    delete(layout.buildDirectory)
}
