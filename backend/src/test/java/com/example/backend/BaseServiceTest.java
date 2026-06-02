package com.example.backend;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Base class for service unit tests.
 * Uses Mockito for mocking dependencies without Spring context.
 */
@ExtendWith(MockitoExtension.class)
public abstract class BaseServiceTest {
    // Common test utilities can be added here
}
