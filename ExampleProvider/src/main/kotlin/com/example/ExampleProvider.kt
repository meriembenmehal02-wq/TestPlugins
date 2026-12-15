package com.example

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import org.jsoup.nodes.Element

class ExampleProvider : MainAPI() {
    override var mainUrl = "https://astvdrama.net"
    override var name = "Asia Drama"
    override val hasMainPage = true
    override var lang = "ar"
    override val supportedTypes = setOf(
        TvType.AsianDrama,
        TvType.TvSeries,
        TvType.Movie
    )

    override suspend fun getMainPage(
        page: Int,
        request: MainPageRequest
    ): HomePageResponse {
        val document = app.get("$mainUrl/home/").document
        val home = document.select("article, .post, .item, div:has(> a > img)").mapNotNull {
            it.toSearchResult()
        }.distinctBy { it.url }
        return newHomePageResponse("أحدث الإضافات", home)
    }

    private fun Element.toSearchResult(): SearchResponse? {
        val linkElement = this.selectFirst("a") ?: return null
        val href = fixUrl(linkElement.attr("href"))
        if (href == mainUrl || href == "$mainUrl/") return null

        val img = this.selectFirst("img")
        val title = img?.attr("title")?.trim()
            ?: img?.attr("alt")?.trim()
            ?: linkElement.attr("title").trim()
            ?: this.text().trim()

        if (title.isEmpty()) return null

        val posterUrl = img?.attr("data-src")?.ifEmpty { null }
            ?: img?.attr("src")

        return newTvSeriesSearchResponse(title, href, TvType.AsianDrama) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val document = app.get("$mainUrl/?s=$query").document
        return document.select("article, .post, .item").mapNotNull {
            it.toSearchResult()
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document
        val title = document.selectFirst("h1")?.text()?.trim() ?: return null
        val poster = document.selectFirst(".poster img, article img, meta[property='og:image']")
            ?.let { it.attr("content").ifEmpty { it.attr("src") } }
        val description = document.selectFirst(".story, .description, .entry-content p")?.text()?.trim()

        val episodes = document.select("a[href*='حلقة'], .episodes a, .episodios a").mapNotNull { ep ->
            val epUrl = fixUrl(ep.attr("href"))
            val epName = ep.text().trim()
            if (epName.isEmpty()) return@mapNotNull null
            newEpisode(epUrl) {
                this.name = epName
            }
        }.reversed()

        return if (episodes.isNotEmpty()) {
            newTvSeriesLoadResponse(title, url, TvType.AsianDrama, episodes) {
                this.posterUrl = poster
                this.plot = description
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster
                this.plot = description
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document
        val iframes = document.select("iframe")
        for (i in 0 until iframes.size) {
            val frame = iframes[i]
            val src = frame.attr("src").ifEmpty { frame.attr("data-src") }
            if (src.isNotEmpty()) {
                loadExtractor(fixUrl(src), data, subtitleCallback, callback)
            }
        }
        return true
    }
}
