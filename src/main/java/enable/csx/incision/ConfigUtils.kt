package enable.csx.incision

import taboolib.module.configuration.Config
import taboolib.module.configuration.Configuration

object ConfigUtils {
    @Config(autoReload = true)
    lateinit var config: Configuration
}