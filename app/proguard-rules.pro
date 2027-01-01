# Preserve line numbers for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson serialization for Room TypeConverters and SharedPreferences
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.kshitiz.samachar24.data.local.entity.** { *; }
-keep class com.kshitiz.samachar24.usecase.FeedItem { *; }
-keep class com.kshitiz.samachar24.util.SharedPrefManager$SourceHealth { *; }
-keep class com.kshitiz.samachar24.data.model.** { *; }
-keep class com.kshitiz.samachar24.data.repository.NewsRepository$RssCatalogPayload { *; }
-keep class com.kshitiz.samachar24.data.repository.NewsRepository$RssCatalogEntry { *; }
-keep class com.kshitiz.samachar24.data.repository.LiveMediaRepository$CatalogPayload { *; }
-keep class com.kshitiz.samachar24.data.repository.LiveMediaRepository$CatalogEntry { *; }
-keep class com.prof18.rssparser.model.** { *; }

# Suppress harmless optional warnings from Jsoup
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
