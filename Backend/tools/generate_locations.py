"""Builds the country and city lists that the backend loads into the database at startup.

Source: GeoNames (https://www.geonames.org), licensed CC BY 4.0, through the geonamescache package.
Every country is kept. A city is kept when its population is at least MIN_CITY_POPULATION or it is
the capital of its country, so small countries always have at least one city to choose.

Usage (from the Backend folder):
    pip install geonamescache
    python tools/generate_locations.py
"""
import unicodedata
from pathlib import Path

import geonamescache

MIN_CITY_POPULATION = 100_000
OUTPUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "locations"


def clean(text: str) -> str:
    return " ".join(text.split())


def same_name_key(text: str) -> str:
    """MySQL compares names without case or accents, so "Bogota" and "Bogotá" would collide."""
    stripped = "".join(c for c in unicodedata.normalize("NFKD", text) if not unicodedata.combining(c))
    return stripped.casefold()


def main() -> None:
    cache = geonamescache.GeonamesCache()
    countries = cache.get_countries()
    all_cities = cache.get_cities().values()

    country_rows = sorted((clean(c["name"]), c["iso"]) for c in countries.values())

    best = {}
    for city in all_cities:
        iso = city["countrycode"]
        name = clean(city["name"])
        if iso not in countries or not name:
            continue
        capital = clean(countries[iso]["capital"] or "")
        if city["population"] >= MIN_CITY_POPULATION or name == capital:
            key = (iso, name)
            if key not in best or city["population"] > best[key]:
                best[key] = city["population"]

    for iso, country in countries.items():
        capital = clean(country["capital"] or "")
        if capital and (iso, capital) not in best:
            best[(iso, capital)] = 0

    # Keep one spelling per city: the larger place, and the plain-letter spelling when sizes tie.
    unique = {}
    for (iso, name), population in best.items():
        key = (iso, same_name_key(name))
        rank = (population, name.isascii(), name)
        if key not in unique or rank > unique[key][0]:
            unique[key] = (rank, name)
    best = {(key[0], name): rank[0] for key, (rank, name) in unique.items()}

    city_rows = sorted(best.keys(), key=lambda key: (key[0], key[1].casefold()))

    with open(OUTPUT / "countries.tsv", "w", encoding="utf-8", newline="\n") as handle:
        for name, iso in country_rows:
            handle.write(f"{iso}\t{name}\n")

    with open(OUTPUT / "cities.tsv", "w", encoding="utf-8", newline="\n") as handle:
        for iso, name in city_rows:
            handle.write(f"{iso}\t{name}\n")

    print(f"{len(country_rows)} countries, {len(city_rows)} cities")


if __name__ == "__main__":
    main()
