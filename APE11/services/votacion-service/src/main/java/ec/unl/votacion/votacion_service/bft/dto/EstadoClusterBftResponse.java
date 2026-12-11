package ec.unl.votacion.votacion_service.bft.dto;

import java.util.List;

public record EstadoClusterBftResponse(
        int nodoConsultado,
        Integer coordinadorId,
        int totalNodos,
        int nodosVivos,
        int bizantinosDeclarados,
        int f,
        int quorumRequerido,
        boolean seguridadValida,
        List<NodoBftView> nodos
) {
}
