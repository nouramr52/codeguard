// Fake analyzer that fails without printing a result.
process.stderr.write('Exception in thread "main" java.lang.OutOfMemoryError\n');
process.exit(1);
