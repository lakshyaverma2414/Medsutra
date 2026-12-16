# MedSutra Phase 10 — Laboratory Management

## Workflow
Doctor/clinical order → Lab queue → Sample collection → Processing → Result finalization → Patient EHR → Lab billing.

## Statuses
- ORDERED: order created and waiting for specimen collection.
- SAMPLE_COLLECTED: specimen registered and ready for processing.
- PROCESSING: laboratory processing has started.
- COMPLETED: final result recorded and billing posted.
- CANCELLED remains reserved for future cancellation workflow.

## New backend capabilities
- Lab test catalog with code, specimen type, reference range, unit and price.
- Lab orders can reference a test code; the backend copies catalog name/specimen and price.
- Sample collection requires a sample ID.
- Processing is only allowed after collection.
- Final results require a result summary and can only finalize active processing/collected orders.
- Finalization updates the order, creates/updates the report, and posts the configured lab charge transactionally.
- Patient-scoped lab-order retrieval is available.

## APIs
GET /lab/tests
POST /lab/tests
GET /lab/orders
GET /lab/orders/patient/{patientId}
POST /lab/orders
POST /lab/orders/{id}/collect
POST /lab/orders/{id}/process
POST /lab/orders/{id}/report
GET /lab/reports/patient/{patientId}

## Frontend
Hospital Management now has a Laboratory tab with:
- Lab metrics
- Test selection from catalog
- Lab order creation
- Queue visibility
- Sample collection
- Processing
- Result finalization

## Validation
Java source brace validation passed. Full Maven and frontend build were not executable in the current environment because Maven and frontend dependencies/node_modules are unavailable.
