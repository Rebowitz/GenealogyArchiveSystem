package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.preservation.DestructionProcessor;
import org.genealogyarchive.preservation.IngestionService;
import org.genealogyarchive.preservation.IntegrityService;
import org.genealogyarchive.preservation.OperationAdminService;
import org.genealogyarchive.preservation.OperationEffects.UnconvertedPathException;
import org.genealogyarchive.preservation.OperationProcessor;
import org.genealogyarchive.preservation.PreservationContext;
import org.genealogyarchive.preservation.RecoveryService;
import org.genealogyarchive.preservation.RepairService;
import org.genealogyarchive.preservation.UnresolvedObjects;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;

/**
 * Test-only assembly of the product's converted preservation services over durable ownership (Gate C increments C9, C11):
 * ingest, repair, quarantine, recovery, administration, unresolved objects and integrity. It has no File service, and
 * destruction (Group 4) refuses. What those need, the advisory lock and the
 * ordinary transaction of {@link PreservationContext}, refuses here, so a converted service cannot fall back on them, and
 * the destruction processor that recovery is given can start nothing.
 */
record IsolatedPreservation(PreservationContext context, IngestionService ingestion, RepairService repair,
                            OperationProcessor processor, RecoveryService recovery, OperationAdminService operations,
                            UnresolvedObjects unresolved, IntegrityService integrity) {

    /** @param product a context on the DataSource the effects use */
    static IsolatedPreservation over(PreservationContext product, OwnedOperationEffects effects) {
        DataSource none = (DataSource) Proxy.newProxyInstance(IsolatedPreservation.class.getClassLoader(),
                new Class<?>[] {DataSource.class}, (p, m, args) -> switch (m.getName()) {
                    case "equals" -> p == args[0];
                    case "hashCode" -> System.identityHashCode(p);
                    case "toString" -> "no ordinary connection";
                    default -> throw new UnconvertedPathException("a use of the ordinary lock or transaction");
                });
        PreservationContext ctx = new PreservationContext(product.operations(), product.contents(), product.files(),
                product.integrity(), product.quarantine(), product.unresolved(), product.archives(), product.volumes(),
                product.friendlyIds(), new OperationLocks(none), Transactions.template(none), product.recorder(),
                product.jobs(), product.roots(), product.settings(), product.clock(), product.faults(), effects);
        IngestionService ingestion = new IngestionService(ctx);
        OperationProcessor processor = new OperationProcessor(ctx);
        return new IsolatedPreservation(ctx, ingestion, new RepairService(ctx, ingestion), processor,
                new RecoveryService(ctx, processor, new DestructionProcessor(ctx)), new OperationAdminService(ctx),
                new UnresolvedObjects(ctx), new IntegrityService(ctx));
    }
}
