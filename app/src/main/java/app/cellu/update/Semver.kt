package app.cellu.update

/** Compares "v1.2.3" style versions. Returns >0 when a is newer than b. Unparseable input counts as 0.0.0. */
object Semver {
    fun parse(v: String): List<Int> {
        val core = v.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        val parts = core.split('.').map { it.toIntOrNull() ?: 0 }
        return (parts + listOf(0, 0, 0)).take(3)
    }

    fun compare(a: String, b: String): Int {
        val x = parse(a); val y = parse(b)
        for (i in 0..2) if (x[i] != y[i]) return x[i].compareTo(y[i])
        return 0
    }

    fun isNewer(remote: String, local: String) = compare(remote, local) > 0

    fun code(v: String): Int { val p = parse(v); return p[0] * 10000 + p[1] * 100 + p[2] }
}
