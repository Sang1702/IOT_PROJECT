package site.viosmash.iot_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.viosmash.iot_backend.model.Light;

public interface LightRepository extends JpaRepository<Light, Integer> {
}


