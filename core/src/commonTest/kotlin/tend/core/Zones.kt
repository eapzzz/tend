package tend.core

/** JS needs a time zone database before TimeZone.of("Europe/Warsaw") works; the JVM has one. */
expect fun loadTimeZones()
