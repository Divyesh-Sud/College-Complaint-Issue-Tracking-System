package com.college.complainttracker.repository;

import com.college.complainttracker.model.IssuePulse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface IssuePulseRepository extends JpaRepository<IssuePulse, Long> {

    Optional<IssuePulse> findByMatchKey(String matchKey);

    @Query("""
        select distinct p
        from IssuePulse p
        left join fetch p.followers
        order by p.updatedAt desc
        """)
    List<IssuePulse> findBoard();
}