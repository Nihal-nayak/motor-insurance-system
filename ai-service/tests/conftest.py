"""
Pytest configuration for the AI service test suite.

Registers the anyio marker and provides shared fixtures.
"""

import pytest


def pytest_configure(config):
    """Register custom markers."""
    config.addinivalue_line(
        "markers", "anyio: mark test as async (anyio backend)"
    )
