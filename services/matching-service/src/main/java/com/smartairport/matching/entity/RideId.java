package com.smartairport.matching.entity;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Composite primary key for the partitioned {@code rides} table.
 * Required because the partition key (created_at) is part of the PK.
 */
public class RideId implements Serializable {

    private UUID id;
    private OffsetDateTime createdAt;

    public RideId() {}

    public RideId(UUID id, OffsetDateTime createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideId rideId = (RideId) o;
        return Objects.equals(id, rideId.id) && Objects.equals(createdAt, rideId.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, createdAt);
    }
}
