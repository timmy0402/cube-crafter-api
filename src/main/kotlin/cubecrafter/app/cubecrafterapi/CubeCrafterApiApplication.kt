package cubecrafter.app.cubecrafterapi

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class CubeCrafterApiApplication

fun main(args: Array<String>) {
    runApplication<CubeCrafterApiApplication>(*args)
}
