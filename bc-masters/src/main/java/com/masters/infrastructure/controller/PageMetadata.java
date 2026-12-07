package com.masters.infrastructure.controller;

public record PageMetadata(int page, int size, long totalElements, int totalPages) {
}
