package pt.tecnico.ChainOfProduct.groupserver.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pt.tecnico.ChainOfProduct.groupserver.domain.Group;

import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<Group, Long> {
    
    /**
     * Find group by its name.
     */
    Optional<Group> findByName(String name);
    
    /**
     * Check if a group with this name exists.
     */
    boolean existsByName(String name);
}
