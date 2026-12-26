package ma.uca.mlia.ocp.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * Ajouter une regle de remise ne demande aucune modification : le
 * @ComponentScan la decouvre.
 */
@Configuration
@ComponentScan("ma.uca.mlia.ocp")
public class ConfigOcp {
}