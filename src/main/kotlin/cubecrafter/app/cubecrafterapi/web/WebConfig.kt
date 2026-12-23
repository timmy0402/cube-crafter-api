package cubecrafter.app.cubecrafterapi.web

import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebConfig : WebMvcConfigurer {
    /** The API is public and has no logins, so any website may read from it. */
    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/v1/**").allowedOrigins("*").allowedMethods("GET")
    }
}
