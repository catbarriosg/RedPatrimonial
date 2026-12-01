package com.redpatrimonial.ms_recintos.config;

import com.redpatrimonial.ms_recintos.enums.TipoMultimedia;
import com.redpatrimonial.ms_recintos.models.Multimedia;
import com.redpatrimonial.ms_recintos.models.Recinto;
import com.redpatrimonial.ms_recintos.repositories.MultimediaRepository;
import com.redpatrimonial.ms_recintos.repositories.RecintoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Galería inicial de los recintos (CU-03): fotografías reales de Wikimedia Commons con licencia
 * Creative Commons BY-SA. La licencia exige atribución, por eso cada descripción indica autor y licencia.
 * Se carga solo si la tabla de multimedia está vacía; así también funciona con una base ya poblada.
 */
@Component
public class GaleriaInicial {

    private static final Logger log = LoggerFactory.getLogger(GaleriaInicial.class);

    private static final String COMMONS = "https://upload.wikimedia.org/wikipedia/commons/thumb/";

    private record Foto(String recinto, String ruta, String descripcion) {
    }

    private static final List<Foto> FOTOS = List.of(
            new Foto("Iglesia de San Francisco",
                    "e/e0/Iglesia_San_Francisco_de_Alameda.jpg/960px-Iglesia_San_Francisco_de_Alameda.jpg",
                    "Fachada · Foto: Rjcastillo, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Iglesia de San Francisco",
                    "f/fb/Vista_Interior_Iglesia_San_Francisco_de_As%C3%ADs.jpg/960px-Vista_Interior_Iglesia_San_Francisco_de_As%C3%ADs.jpg",
                    "Interior · Foto: Rjcastillo, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Catedral Metropolitana",
                    "3/37/Catedral_Metropolitana_de_Santiago_I.jpg/960px-Catedral_Metropolitana_de_Santiago_I.jpg",
                    "Fachada · Foto: Rjcastillo, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Catedral Metropolitana",
                    "b/bb/Chile_-_Santiago_-_Catedral_Metropolitana_de_Santiago_-_Hauptschiff.jpg/960px-Chile_-_Santiago_-_Catedral_Metropolitana_de_Santiago_-_Hauptschiff.jpg",
                    "Nave central · Foto: HaSt, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Basílica de la Merced",
                    "8/8f/Basilica_de_la_merced_frente.jpg/960px-Basilica_de_la_merced_frente.jpg",
                    "Frontis · Foto: Fflemingl, CC BY-SA 3.0, Wikimedia Commons"),
            new Foto("Basílica de la Merced",
                    "1/17/Bas%C3%ADlica_de_La_Merced_de_Santiago.JPG/960px-Bas%C3%ADlica_de_La_Merced_de_Santiago.JPG",
                    "Vista exterior · Foto: Jaime Soto Ceura, CC BY-SA 3.0, Wikimedia Commons"),
            new Foto("Iglesia de Santo Domingo",
                    "7/77/Iglesia_de_Santo_Domingo%2C_Santiago_20230521.jpg/960px-Iglesia_de_Santo_Domingo%2C_Santiago_20230521.jpg",
                    "Fachada · Foto: Carlos Figueroa Rojas, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Iglesia de Santo Domingo",
                    "b/b3/Iglesia_de_Santo_Domingo_Santiago_2.jpg/960px-Iglesia_de_Santo_Domingo_Santiago_2.jpg",
                    "Vista exterior · Foto: Dleivadomi, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Basílica de los Sacramentinos",
                    "a/a9/Basilica_de_Los_Sacramentinos_06.JPG/960px-Basilica_de_Los_Sacramentinos_06.JPG",
                    "Vista exterior · Foto: Francisco Taibo, CC BY-SA 3.0, Wikimedia Commons"),
            new Foto("Basílica de los Sacramentinos",
                    "d/db/Iglesia_de_los_Sacramentinos_-_A740529.jpg/960px-Iglesia_de_los_Sacramentinos_-_A740529.jpg",
                    "Fachada · Foto: Rjcastillo, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Basílica de la Recoleta Dominica",
                    "8/87/Iglesia_de_la_Recoleta_Dominica%2C_Recoleta%2C_Santiago_20240505.jpg/960px-Iglesia_de_la_Recoleta_Dominica%2C_Recoleta%2C_Santiago_20240505.jpg",
                    "Fachada · Foto: Carlos Figueroa Rojas, CC BY-SA 4.0, Wikimedia Commons"),
            new Foto("Basílica de la Recoleta Dominica",
                    "8/81/Frontis_Iglesia_de_la_Recoleta_Dom%C3%ADnica.JPG/960px-Frontis_Iglesia_de_la_Recoleta_Dom%C3%ADnica.JPG",
                    "Frontis · Foto: Diego.Claro, CC BY-SA 3.0, Wikimedia Commons")
    );

    @Autowired
    private RecintoRepository recintoRepository;

    @Autowired
    private MultimediaRepository multimediaRepository;

    public void cargarSiFalta() {
        if (multimediaRepository.count() > 0) {
            return;
        }
        Map<String, Recinto> porNombre = recintoRepository.findAll().stream()
                .collect(Collectors.toMap(Recinto::getNombreOficial, Function.identity(), (a, b) -> a));
        int orden = 0;
        int cargadas = 0;
        for (Foto foto : FOTOS) {
            Recinto recinto = porNombre.get(foto.recinto());
            if (recinto == null) {
                continue;
            }
            Multimedia multimedia = new Multimedia();
            multimedia.setRecinto(recinto);
            multimedia.setTipo(TipoMultimedia.IMAGEN);
            multimedia.setUrl(COMMONS + foto.ruta());
            multimedia.setDescripcion(foto.descripcion());
            multimedia.setOrden(++orden);
            multimediaRepository.save(multimedia);
            cargadas++;
        }
        log.info("[GaleriaInicial] {} fotografías cargadas en la galería", cargadas);
    }
}
