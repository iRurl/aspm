from __future__ import annotations
from django.utils.translation import gettext_lazy as _

from django_filters import CharFilter

from dojo.api_helpers.filters import StaticMethodFilters
from dojo.location.api.filters import AbstractedLocationFilter


class URLFilter(AbstractedLocationFilter):

    """Filter for the URL Model."""

    StaticMethodFilters.create_char_filters("protocol", _("Protocol"), locals())
    StaticMethodFilters.create_char_filters("user_info", _("User Info"), locals())
    StaticMethodFilters.create_char_filters("host", _("Host"), locals())
    StaticMethodFilters.create_char_filters("path", _("Path"), locals())
    StaticMethodFilters.create_integer_filters("port", _("Port"), locals())
    StaticMethodFilters.create_char_filters("query", _("Query Parameters"), locals())
    StaticMethodFilters.create_char_filters("fragment", _("Fragment"), locals())
    host = CharFilter(
        field_name="host",
        lookup_expr="iexact",
        help_text=_("Host: Exact Match"),
    )
    StaticMethodFilters.create_ordering_filters(
        locals(),
        (
            "id",
            "protocol",
            "host",
            "user_info",
            "path",
            "port",
            "query",
            "fragment",
            "created_at",
            "updated_at",
            "active_findings",
        ),
    )
