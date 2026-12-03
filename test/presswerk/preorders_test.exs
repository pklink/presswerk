defmodule Presswerk.PreordersTest do
  use Presswerk.DataCase

  import Presswerk.PreordersFixtures

  alias Presswerk.Preorders
  alias Presswerk.Preorders.Preorder

  @valid %{artist: "Boygenius", album: "The Record"}

  describe "create_preorder/1" do
    test "legt mit Pflichtfeldern an, Status ist :preordered" do
      assert {:ok, %Preorder{} = p} = Preorders.create_preorder(@valid)
      assert p.artist == "Boygenius"
      assert p.status == :preordered
    end

    test "speichert optionale Felder" do
      attrs =
        Map.merge(@valid, %{
          shop: "Bandcamp",
          ordered_at: ~D[2026-10-01],
          release_date: ~D[2026-11-20],
          status: :shipped,
          notes: "Splatter"
        })

      assert {:ok, p} = Preorders.create_preorder(attrs)
      assert p.shop == "Bandcamp"
      assert p.release_date == ~D[2026-11-20]
      assert p.status == :shipped
    end

    test "speichert Preis als Decimal" do
      attrs = Map.put(@valid, :price, Decimal.from_float(24.99))
      assert {:ok, p} = Preorders.create_preorder(attrs)
      assert p.price == Decimal.from_float(24.99)
    end

    test "Album ist Pflicht" do
      assert {:error, cs} = Preorders.create_preorder(%{})
      assert %{album: ["can't be blank"]} = errors_on(cs)
    end

    test "Artist ist optional, auch beim Bearbeiten" do
      assert {:ok, p} = Preorders.create_preorder(%{album: "Ohne Interpret"})
      assert p.artist == nil
      assert {:ok, p} = Preorders.update_preorder(p, %{artist: "Jetzt mit Interpret"})
      assert {:ok, p} = Preorders.update_preorder(p, %{artist: ""})
      assert p.artist == nil
    end

    test "Album ohne Artist bleibt eindeutig" do
      assert {:ok, _} = Preorders.create_preorder(%{album: "Ohne Interpret"})
      assert {:error, cs} = Preorders.create_preorder(%{album: "Ohne Interpret"})
      assert %{artist: ["This record has already been added."]} = errors_on(cs)
    end

    test "Artist nur mit Leerzeichen wird NULL" do
      assert {:ok, p} = Preorders.create_preorder(%{artist: "   ", album: "Leerzeichen"})
      assert p.artist == nil
      assert Preorders.get_preorder!(p.id).artist == nil
    end

    test "ungültiger Status wird abgelehnt" do
      assert {:error, cs} = Preorders.create_preorder(Map.put(@valid, :status, "kaputt"))
      assert %{status: [_]} = errors_on(cs)
    end

    test "negativer Preis wird abgelehnt" do
      attrs = Map.put(@valid, :price, Decimal.from_float(-10.00))
      assert {:error, cs} = Preorders.create_preorder(attrs)
      assert %{price: [_]} = errors_on(cs)
    end

    test "Preis mit mehr als 2 Dezimalstellen wird abgelehnt" do
      attrs = Map.put(@valid, :price, Decimal.from_float(10.123))
      assert {:error, cs} = Preorders.create_preorder(attrs)
      assert %{price: ["Price must have at most 2 decimal places"]} = errors_on(cs)
    end

    test "rejects prices at or above the upper limit" do
      for price <- ["1000000000", "1e33"] do
        assert {:error, cs} = Preorders.create_preorder(Map.put(@valid, :price, price))
        assert %{price: ["must be less than 1000000000"]} = errors_on(cs)
      end
    end

    test "the largest allowed price survives storage and display" do
      assert {:ok, p} = Preorders.create_preorder(Map.put(@valid, :price, "999999999.99"))
      p = Preorders.get_preorder!(p.id)

      assert Decimal.equal?(p.price, Decimal.new("999999999.99"))
      assert PresswerkWeb.PreorderComponents.format_price(p.price) == "999999999.99 EUR"
    end

    test "Dublette wird mit freundlicher Meldung abgelehnt" do
      assert {:ok, _} = Preorders.create_preorder(@valid)
      assert {:error, cs} = Preorders.create_preorder(@valid)
      assert %{artist: ["This record has already been added."]} = errors_on(cs)
    end

    test "gleicher Artist mit anderem Album ist erlaubt" do
      assert {:ok, _} = Preorders.create_preorder(@valid)
      assert {:ok, _} = Preorders.create_preorder(%{@valid | album: "Anderes"})
    end
  end

  describe "update_preorder/2" do
    test "rejects an oversized price without changing the stored price" do
      p = preorder_fixture(%{price: "24.99"})

      assert {:error, cs} = Preorders.update_preorder(p, %{price: "1e33"})
      assert %{price: ["must be less than 1000000000"]} = errors_on(cs)
      assert Decimal.equal?(Preorders.get_preorder!(p.id).price, Decimal.new("24.99"))
    end

    test "aktualisiert" do
      p = preorder_fixture()
      assert {:ok, p} = Preorders.update_preorder(p, %{status: :received, shop: "Shop"})
      assert p.status == :received
      assert Preorders.get_preorder!(p.id).shop == "Shop"
    end

    test "validiert und schützt vor Dubletten" do
      a = preorder_fixture()
      b = preorder_fixture()
      assert {:error, cs} = Preorders.update_preorder(b, %{album: ""})
      assert %{album: ["can't be blank"]} = errors_on(cs)

      assert {:error, cs} = Preorders.update_preorder(b, %{artist: a.artist, album: a.album})
      assert %{artist: ["This record has already been added."]} = errors_on(cs)
    end
  end

  describe "quick_update_status/2" do
    test "persists every allowed transition with atom and string targets" do
      for {source, target} <- [
            {:preordered, :shipped},
            {:preordered, :received},
            {:shipped, :received}
          ],
          input <- [target, Atom.to_string(target)] do
        p = preorder_fixture(%{status: source, notes: "Keep these notes"})

        assert {:ok, updated} = Preorders.quick_update_status(p, input)
        assert updated.status == target
        assert Preorders.get_preorder!(p.id).status == target
        assert updated.notes == p.notes
      end
    end

    test "rejects all other transitions and unknown targets without changing the record" do
      for source <- Preorder.statuses(),
          target <- Preorder.statuses() ++ ["unknown", nil],
          target not in Preorder.quick_status_targets(source) do
        p = preorder_fixture(%{status: source})

        assert {:error, :invalid_transition} = Preorders.quick_update_status(p, target)
        assert Preorders.get_preorder!(p.id) == p
      end
    end

    test "stale quick actions cannot overwrite receipt or cancellation" do
      for {source, target} <- [
            {:preordered, :shipped},
            {:preordered, :received},
            {:shipped, :received}
          ],
          newer_status <- [:received, :cancelled] do
        p = preorder_fixture(%{status: source})
        assert {:ok, _} = Preorders.update_preorder(p, %{status: newer_status})

        assert {:error, :stale} = Preorders.quick_update_status(p, target)
        assert Preorders.get_preorder!(p.id).status == newer_status
      end
    end

    test "keeps changeset validation and returns saving errors" do
      p = preorder_fixture()
      invalid = %{p | album: ""}

      assert {:error, changeset} = Preorders.quick_update_status(invalid, :shipped)
      assert %{album: ["can't be blank"]} = errors_on(changeset)
      assert Preorders.get_preorder!(p.id) == p
    end

    test "manual edits can still change any status" do
      p = preorder_fixture(%{status: :received})
      assert {:ok, updated} = Preorders.update_preorder(p, %{status: :preordered})
      assert updated.status == :preordered
    end
  end

  test "delete_preorder/1 löscht" do
    p = preorder_fixture()
    assert {:ok, _} = Preorders.delete_preorder(p)
    assert_raise Ecto.NoResultsError, fn -> Preorders.get_preorder!(p.id) end
  end

  describe "list_preorders/1" do
    setup do
      a = preorder_fixture(%{artist: "Zebra", album: "Eins", release_date: ~D[2026-12-01]})

      b =
        preorder_fixture(%{
          artist: "alpha",
          album: "Zwei",
          release_date: ~D[2026-11-01],
          status: :received
        })

      c = preorder_fixture(%{artist: "Mitte", album: "Drei"})
      %{a: a, b: b, c: c}
    end

    test "sortiert nach Release-Datum, ohne Datum zuletzt", %{a: a, b: b, c: c} do
      assert Enum.map(Preorders.list_preorders(), & &1.id) == [b.id, a.id, c.id]
    end

    test "sortiert nach Artist (ohne Groß-/Kleinschreibung)", %{a: a, b: b, c: c} do
      assert Enum.map(Preorders.list_preorders(sort: :artist), & &1.id) == [b.id, c.id, a.id]
    end

    test "sucht in Artist und Album", %{a: a, c: c} do
      assert [%{id: id}] = Preorders.list_preorders(search: "zebra")
      assert id == a.id
      assert [%{id: id}] = Preorders.list_preorders(search: "drei")
      assert id == c.id
      assert Preorders.list_preorders(search: "nix") == []
    end

    test "Suche behandelt % und _ wörtlich" do
      assert Preorders.list_preorders(search: "%") == []
    end

    test "filtert nach Status als String und Atom", %{b: b} do
      assert [%{id: id}] = Preorders.list_preorders(status: "received")
      assert id == b.id
      assert [%{id: id}] = Preorders.list_preorders(status: :received)
      assert id == b.id
    end

    test "leerer oder ungültiger Status filtert nicht", %{a: a, b: b, c: c} do
      ids = Enum.sort([a.id, b.id, c.id])

      for status <- ["", "all", nil, "bogus", "artist", :artist] do
        assert Enum.sort(Enum.map(Preorders.list_preorders(status: status), & &1.id)) == ids
      end
    end
  end

  describe "Dashboard" do
    test "stats/0 zählt offen (vorbestellt + versendet), erhalten, storniert" do
      preorder_fixture(%{status: :preordered})
      preorder_fixture(%{status: :shipped})
      preorder_fixture(%{status: :received})
      preorder_fixture(%{status: :cancelled})
      preorder_fixture(%{status: :cancelled})

      assert Preorders.stats() == %{open: 2, received: 1, cancelled: 2}
    end

    test "open_by_release_month/0 groups open preorders by release month" do
      preorder_fixture(%{artist: "B", release_date: ~D[2026-12-05]})
      preorder_fixture(%{artist: "A", release_date: ~D[2026-11-20]})
      preorder_fixture(%{artist: "C", release_date: ~D[2026-12-01]})
      preorder_fixture(%{release_date: ~D[2026-11-01], status: :received})
      preorder_fixture(%{release_date: ~D[2026-11-01], status: :cancelled})
      preorder_fixture(%{release_date: nil})

      assert [
               {~D[2026-11-01], [%{artist: "A"}]},
               {~D[2026-12-01], [%{artist: "C"}, %{artist: "B"}]}
             ] =
               Preorders.open_by_release_month()
    end

    test "open_by_release_month/0 includes past release dates for both open statuses" do
      release_date = Date.add(Date.utc_today(), -1)
      preordered = preorder_fixture(%{release_date: release_date, status: :preordered})
      shipped = preorder_fixture(%{release_date: release_date, status: :shipped})

      assert [{month, preorders}] = Preorders.open_by_release_month()
      assert month == Date.beginning_of_month(release_date)
      assert Enum.sort(Enum.map(preorders, & &1.id)) == Enum.sort([preordered.id, shipped.id])
    end
  end
end
