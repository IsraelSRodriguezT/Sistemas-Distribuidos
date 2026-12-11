package ec.unl.votacion.votacion_service.bft.repository;

import ec.unl.votacion.votacion_service.bft.entity.RondaBft;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface RondaBftRepository extends JpaRepository<RondaBft, UUID> {

    List<RondaBft> findAllByOrderByNumeroDesc(Pageable pageable);

    @Query("select coalesce(max(r.numero), 0) from RondaBft r")
    long maxNumero();
}
