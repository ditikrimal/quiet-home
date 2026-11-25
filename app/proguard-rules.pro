-keep class app.quiet.home.** { *; }

# hidden API bypass mirrors ART internals; must not be shrunk
-keep class org.lsposed.hiddenapibypass.** { *; }
