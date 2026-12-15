package com.lagradost

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element

class ArabDramaProvider : MainAPI() {
    override var mainUrl = "https://arab-drama.me"
    override var name = "ArabDrama"
    override val hasMainPage = true
    override var lang = "ar"
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.AsianDrama, TvType.Movie)

    override val mainPage = mainPageOf(
        "$mainUrl/all?page=" to "أحدث الدراما والأفلام",
        "$mainUrl/all?type=serie&page=" to "مسلسلات آسيوية",
        "$mainUrl/all?type=movie&page=" to "أفلام آسيوية"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val document = app.get(request.data + page).document
        val home = document.select("div.drama-item, article, div.card, div.post").mapNotNull {
            it.toSearchResult()
        }
        return newHomePageResponse(request.name, home)
    }

    private fun Element.toSearchResult(): SearchResponse? {
        val linkElement = this.selectFirst("a") ?: return null
        val href = fixUrl(linkElement.attr("href"))
        val title = this.selectFirst("h3, h2, .title")?.text()?.trim() 
            ?: linkElement.attr("title").ifEmpty { linkElement.text().trim() }
        if (title.isEmpty()) return null

        val posterUrl = fixUrlNull(
            this.selectFirst("img")?.attr("data-src")?.ifEmpty { null }
                ?: this.selectFirst("img")?.attr("src")
        )

        return newTvSeriesSearchResponse(title, href, TvType.AsianDrama) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val document = app.get("$mainUrl/search?q=$query").document
        return document.select("div.drama-item, article, div.card, div.post").mapNotNull {
            it.toSearchResult()
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document
        val title = document.selectFirst("h1")?.text()?.trim() ?: return null
        val poster = fixUrlNull(document.selectFirst(".poster img, img.cover")?.attr("src"))
        val plot = document.selectFirst(".story, .description, p")?.text()?.trim()

        val episodes = document.select("ul.episodes li a, .episodes-list a, a[href*='episode']").mapNotNull { ep ->
            val epHref = fixUrl(ep.attr("href"))
            val epName = ep.text().trim()
            newEpisode(epHref) {
                this.name = epName
            }
        }.reversed()

        return if (episodes.isNotEmpty()) {
            newTvSeriesLoadResponse(title, url, TvType.AsianDrama, episodes) {
                this.posterUrl = poster
                this.plot = plot
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster
                this.plot = plot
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
        
        document.select("iframe, [data-src], [data-embed]").forEach { element ->
            val embedUrl = element.attr("src").ifEmpty { 
                element.attr("data-src").ifEmpty { element.attr("data-embed") } 
            }
            if (embedUrl.isNotEmpty() && embedUrl.startsWith("http")) {
                loadExtractor(embedUrl, data, subtitleCallback, callback)
            }
        }
        return true
    }
}
