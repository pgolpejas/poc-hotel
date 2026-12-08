package com.reservation.infrastructure.repository.mongo.repository;

import java.util.Collection;
import java.util.List;

import com.reservation.infrastructure.repository.mongo.entity.MasterCountryDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MasterCountryMongoRepository extends MongoRepository<MasterCountryDocument, String> {

  List<MasterCountryDocument> findByActiveTrueAndLookupAliasesIn(Collection<String> lookupAliases);
}
