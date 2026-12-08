#!/bin/bash

# Specify the folder containing the Avro schema files
SCHEMA_REGISTRY_URL="${SCHEMA_REGISTRY_URL:-http://schema-registry:8081}"
SCHEMA_FOLDER="v1/imports"

_log() {
  echo "[ENTRYPOINT] $1"
}

_debug() {
  if [ "$ENTRYPOINT_DEBUG" = "true" ]; then
    echo "[ENTRYPOINT_DEBUG] $1"
  fi
}

register_schemas() {
    # Check if the specified folder exists
    if [ ! -d "$SCHEMA_FOLDER" ]; then
        echo "Error: Folder '$SCHEMA_FOLDER' does not exist."
        exit 1
    fi

    # Find all .avsc files in the folder and iterate over them
    find "$SCHEMA_FOLDER" -name "*.avsc" -type f | while IFS= read -r schema_file; do
        _log "Registering schema $schema_file"

        SCHEMA=$(cat "${schema_file}")
        # _log "Schema is $SCHEMA"

        SUBJECT_NAMESPACE=$(echo "$SCHEMA" | jq -r '.namespace')
        SUBJECT_NAME=$(echo "$SCHEMA" | jq -r '.name')
        SUBJECT="$SUBJECT_NAMESPACE.${SUBJECT_NAME}"
        # _log "Subject is $SUBJECT"

        if [[ "$SUBJECT" == com.masters.event.v1.* \
           || "$SUBJECT" == com.hotel.event.v1.* \
           || "$SUBJECT" == com.room.event.v1.* \
           || "$SUBJECT" == com.reservation.event.v1.* \
           || "$SUBJECT" == com.roomTypeInventory.event.v1.* ]]; then
            if ! curl --fail --silent --show-error -X PUT \
                -H "Content-Type: application/vnd.schemaregistry.v1+json" \
                --data '{"compatibility":"FULL_TRANSITIVE"}' \
                "$SCHEMA_REGISTRY_URL/config/$SUBJECT"; then
                _log "Failed to set FULL_TRANSITIVE compatibility for $SUBJECT"
                exit 1
            fi
        fi

        url="$SCHEMA_REGISTRY_URL/subjects/${SUBJECT}/versions"
        _log "$url"

        SCHEMA_JSON=$(echo '{"schema":""}' | jq --arg schema "$SCHEMA" '.schema = $schema')
        # _log "SCHEMA_JSON is $SCHEMA_JSON"

        CURL=$(echo "curl -X POST -H "Content-Type: application/vnd.schemaregistry.v1+json" --data "$SCHEMA_JSON" "${url}"")
        # _log "Request is $CURL"

        curl -X POST -H "Content-Type: application/vnd.schemaregistry.v1+json" \
        --data "$SCHEMA_JSON" \
        "${url}"

        echo -e "\n--------------------------------------"
    done

}

main(){
  # Wait for Schema Registry to be ready
  while [[ "$(curl -s -o /dev/null -w "%{http_code}" $SCHEMA_REGISTRY_URL)" != "200" ]]; do
    _log "Waiting for Schema Registry to be ready..."
    sleep 5;
  done

  _log "Schema Registry initialized."

  register_schemas || exit 1

  _log "Schemas imported successfully."
}

main
